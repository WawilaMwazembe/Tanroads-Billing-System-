package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Body POSTed to a source systems callback URL. Signed with HMAC-SHA256 in the X-Signature header. */
public record WebhookPayload(String eventId, String eventType, String externalRef, String billNo,
                             String controlNumber, BigDecimal total, BigDecimal paid, BigDecimal balance,
                             String status, String receiptNo, BigDecimal paymentAmount, LocalDateTime occurredAt) { }
