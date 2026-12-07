package tz.go.tanroads.billing.integration;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.EventStatus;
import tz.go.tanroads.billing.domain.IntegrationEvent;
import tz.go.tanroads.billing.domain.SourceSystem;
import tz.go.tanroads.billing.repo.IntegrationEventRepository;
import tz.go.tanroads.billing.repo.SourceSystemRepository;
import tz.go.tanroads.billing.repo.SubSourceRepository;
import tz.go.tanroads.billing.service.AuditService;
import tz.go.tanroads.billing.service.BusinessRuleException;
import tz.go.tanroads.billing.service.Mapper;
import tz.go.tanroads.billing.service.NotFoundException;

/** Registers source systems (e.g. the weighbridge), issues their API keys and manages their notification outbox. */
@Service
public class SourceSystemService {
    private final SourceSystemRepository systems;
    private final SubSourceRepository subSources;
    private final IntegrationEventRepository events;
    private final AuditService audit;
    private final Clock clock;
    private final boolean allowHttpCallbacks;

    public SourceSystemService(SourceSystemRepository systems, SubSourceRepository subSources,
                               IntegrationEventRepository events, AuditService audit, Clock clock,
                               @Value("${app.integration.allow-http-callbacks:false}") boolean allowHttpCallbacks) {
        this.systems = systems; this.subSources = subSources; this.events = events;
        this.audit = audit; this.clock = clock; this.allowHttpCallbacks = allowHttpCallbacks;
    }

    @Transactional
    public SourceSystemCreatedDto register(NewSourceSystemRequest req, String user) {
        return create(req, Secrets.newSecret(), Secrets.newSecret(), user);
    }

    /** Demo only: registers a system with a known key so the README examples work. */
    @Transactional
    public SourceSystemCreatedDto registerWithKnownSecrets(NewSourceSystemRequest req, String apiKey, String secret, String user) {
        return create(req, apiKey, secret, user);
    }

    private SourceSystemCreatedDto create(NewSourceSystemRequest req, String apiKey, String secret, String user) {
        if (systems.findByCode(req.code()).isPresent())
            throw new BusinessRuleException("A source system with code " + req.code() + " already exists");
        for (String code : req.allowedSubSources())
            if (subSources.findByCode(code.trim()).isEmpty())
                throw new BusinessRuleException("Unknown sub-source " + code);
        String url = req.callbackUrl() == null || req.callbackUrl().isBlank() ? null : req.callbackUrl().trim();
        if (url != null) validateCallback(url);

        SourceSystem s = new SourceSystem();
        s.setCode(req.code());
        s.setName(req.name().trim());
        s.setCallbackUrl(url);
        s.setAllowedSubSources(String.join(",", req.allowedSubSources().stream().map(String::trim).toList()));
        s.setApiKeyHash(Secrets.sha256Hex(apiKey));
        s.setWebhookSecret(secret);
        s.setCreatedBy(user);
        systems.save(s);
        audit.log(user, "SOURCE_SYSTEM_REGISTERED", "SourceSystem", s.getCode(), s.getAllowedSubSources());
        return new SourceSystemCreatedDto(Mapper.sourceSystem(s, 0, 0), apiKey, secret);
    }

    private void validateCallback(String url) {
        URI uri;
        try { uri = URI.create(url); } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("Callback URL is not valid");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("https") && !(allowHttpCallbacks && scheme.equals("http")))
            throw new BusinessRuleException("Callback URL must use https" + (allowHttpCallbacks ? " or http" : ""));
        if (uri.getHost() == null) throw new BusinessRuleException("Callback URL has no host");
    }

    @Transactional(readOnly = true)
    public List<SourceSystemDto> list() {
        return systems.findAllByOrderByCodeAsc().stream()
                .map(s -> Mapper.sourceSystem(s, events.countBySourceSystemAndStatus(s, EventStatus.PENDING),
                        events.countBySourceSystemAndStatus(s, EventStatus.FAILED)))
                .toList();
    }

    @Transactional
    public SourceSystemDto setActive(String code, boolean active, String user) {
        SourceSystem s = systems.findByCode(code).orElseThrow(() -> new NotFoundException("Source system " + code + " not found"));
        s.setActive(active);
        audit.log(user, active ? "SOURCE_SYSTEM_ENABLED" : "SOURCE_SYSTEM_DISABLED", "SourceSystem", code, null);
        return Mapper.sourceSystem(s, events.countBySourceSystemAndStatus(s, EventStatus.PENDING),
                events.countBySourceSystemAndStatus(s, EventStatus.FAILED));
    }

    @Transactional(readOnly = true)
    public List<IntegrationEventDto> recentEvents() {
        return events.findTop100ByOrderByIdDesc().stream().map(Mapper::event).toList();
    }

    @Transactional
    public IntegrationEventDto retry(Long eventId, String user) {
        IntegrationEvent e = events.findById(eventId).orElseThrow(() -> new NotFoundException("Event " + eventId + " not found"));
        if (e.getStatus() == EventStatus.DELIVERED) throw new BusinessRuleException("Event already delivered");
        e.retryNow(LocalDateTime.now(clock));
        audit.log(user, "EVENT_RETRY", "IntegrationEvent", String.valueOf(eventId), null);
        return Mapper.event(e);
    }
}
