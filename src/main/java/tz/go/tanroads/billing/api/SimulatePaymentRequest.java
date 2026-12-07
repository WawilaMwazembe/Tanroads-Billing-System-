package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record SimulatePaymentRequest(@Positive BigDecimal amount, String channel) { }
