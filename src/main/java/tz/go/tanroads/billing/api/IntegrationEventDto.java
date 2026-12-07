package tz.go.tanroads.billing.api;

import java.time.LocalDateTime;

public record IntegrationEventDto(Long id, String systemCode, String billNo, String externalRef, String eventType,
                                  String status, int attempts, LocalDateTime nextAttemptAt, String lastError,
                                  LocalDateTime createdAt, LocalDateTime deliveredAt) { }
