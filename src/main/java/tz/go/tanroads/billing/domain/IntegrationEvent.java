package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

/** Outbox row: a notification to send to a source system, retried until it answers 2xx. */
@Entity
@Table(name = "integration_event")
public class IntegrationEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_system_id")
    private SourceSystem sourceSystem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id")
    private Bill bill;

    @Enumerated(EnumType.STRING) private IntegrationEventType eventType;
    private String payload;
    @Enumerated(EnumType.STRING) private EventStatus status = EventStatus.PENDING;
    private int attempts;
    private LocalDateTime nextAttemptAt;
    private String lastError;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime deliveredAt;

    public void markDelivered(LocalDateTime now) {
        attempts++;
        status = EventStatus.DELIVERED;
        deliveredAt = now;
        lastError = null;
    }

    /** Backoff 1, 2, 4 ... minutes, capped at 60; gives up after maxAttempts. */
    public void markFailedAttempt(String error, LocalDateTime now, int maxAttempts) {
        attempts++;
        lastError = error == null ? "unknown error" : (error.length() > 500 ? error.substring(0, 500) : error);
        if (attempts >= maxAttempts) {
            status = EventStatus.FAILED;
        } else {
            long minutes = Math.min(60, 1L << Math.min(attempts - 1, 6));
            nextAttemptAt = now.plus(Duration.ofMinutes(minutes));
        }
    }

    public void retryNow(LocalDateTime now) {
        status = EventStatus.PENDING;
        nextAttemptAt = now;
    }

    public Long getId() { return id; }
    public SourceSystem getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(SourceSystem sourceSystem) { this.sourceSystem = sourceSystem; }
    public Bill getBill() { return bill; }
    public void setBill(Bill bill) { this.bill = bill; }
    public IntegrationEventType getEventType() { return eventType; }
    public void setEventType(IntegrationEventType eventType) { this.eventType = eventType; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public EventStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getNextAttemptAt() { return nextAttemptAt; }
    public void setNextAttemptAt(LocalDateTime nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }
    public String getLastError() { return lastError; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
}
