package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ChargeResponse(String externalRef, String billNo, String controlNumber, BigDecimal total,
                             BigDecimal paid, BigDecimal balance, LocalDate dueDate, String status,
                             boolean duplicate, List<PaymentDto> payments) { }
