package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentDto(String receiptNo, String controlNumber, String billNo, String customerName,
                         BigDecimal amount, LocalDate paidOn, String channel, String reconStatus) { }
