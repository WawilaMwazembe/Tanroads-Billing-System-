package tz.go.tanroads.billing.integration;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import tz.go.tanroads.billing.domain.EventStatus;
import tz.go.tanroads.billing.domain.IntegrationEvent;
import tz.go.tanroads.billing.repo.IntegrationEventRepository;

/**
 * Sends pending outbox events to each source system's callback URL. A 2xx reply marks the event delivered;
 * anything else is retried with backoff until max-attempts, then marked FAILED for Finance to retry by hand.
 * The HTTP call runs outside any database transaction.
 */
@Component
public class WebhookDispatcher {
    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcher.class);

    private record Delivery(Long id, String url, String secret, String payload) { }

    private final IntegrationEventRepository events;
    private final TransactionTemplate tx;
    private final RestClient http;
    private final Clock clock;
    private final int maxAttempts;

    public WebhookDispatcher(IntegrationEventRepository events, TransactionTemplate tx, RestClient.Builder builder,
                             Clock clock, @Value("${app.integration.max-attempts:20}") int maxAttempts) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.events = events; this.tx = tx; this.http = builder.requestFactory(factory).build();
        this.clock = clock; this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${app.integration.dispatch-interval-ms:10000}")
    public void dispatch() {
        List<Delivery> due = tx.execute(s -> events
                .findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(EventStatus.PENDING, LocalDateTime.now(clock))
                .stream()
                .map(e -> new Delivery(e.getId(), e.getSourceSystem().getCallbackUrl(),
                        e.getSourceSystem().getWebhookSecret(), e.getPayload()))
                .toList());
        if (due == null) return;
        for (Delivery d : due) send(d);
    }

    private void send(Delivery d) {
        String error = null;
        try {
            http.post().uri(d.url())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Event-Id", String.valueOf(d.id()))
                    .header("X-Signature", Secrets.hmacSha256(d.secret(), d.payload()))
                    .body(d.payload())
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            log.warn("Webhook event {} to {} failed: {}", d.id(), d.url(), error);
        }
        final String failure = error;
        tx.executeWithoutResult(s -> {
            IntegrationEvent e = events.findById(d.id()).orElseThrow();
            LocalDateTime now = LocalDateTime.now(clock);
            if (failure == null) e.markDelivered(now);
            else e.markFailedAttempt(failure, now, maxAttempts);
        });
    }
}
