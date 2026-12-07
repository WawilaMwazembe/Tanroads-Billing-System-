package tz.go.tanroads.billing.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.WebhookPayload;
import tz.go.tanroads.billing.domain.*;
import tz.go.tanroads.billing.repo.IntegrationEventRepository;

/**
 * Writes outbox rows in the same transaction as the change they describe, so a payment can never be
 * recorded without its notification (and vice versa). WebhookDispatcher sends them later.
 */
@Service
public class IntegrationEventService {
    private final IntegrationEventRepository events;
    private final ObjectMapper json;
    private final Clock clock;

    public IntegrationEventService(IntegrationEventRepository events, ObjectMapper json, Clock clock) {
        this.events = events; this.json = json; this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Bill bill, IntegrationEventType type, Payment payment) {
        SourceSystem system = bill.getSourceSystem();
        if (system == null || system.getCallbackUrl() == null || system.getCallbackUrl().isBlank()) return;

        LocalDateTime now = LocalDateTime.now(clock);
        WebhookPayload body = new WebhookPayload(UUID.randomUUID().toString(), type.name(), bill.getExternalRef(),
                bill.getBillNo(), bill.getControlNumber(), bill.getTotalAmount(), bill.paidAmount(),
                bill.balance().max(BigDecimal.ZERO), bill.status(LocalDate.now(clock)).name(),
                payment == null ? null : payment.getReceiptNo(), payment == null ? null : payment.getAmount(), now);

        IntegrationEvent e = new IntegrationEvent();
        e.setSourceSystem(system);
        e.setBill(bill);
        e.setEventType(type);
        e.setNextAttemptAt(now);
        try {
            e.setPayload(json.writeValueAsString(body));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialise webhook payload", ex);
        }
        events.save(e);
    }
}
