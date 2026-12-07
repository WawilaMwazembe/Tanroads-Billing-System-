package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardDto(LocalDate today, LocalDate fyStart, BigDecimal collected, BigDecimal billed,
                           BigDecimal outstanding, long billCount, long paymentCount, long overdueCount,
                           BigDecimal overdueAmount, List<SourceTotalsDto> bySource,
                           List<PaymentDto> latestPayments, List<BillSummaryDto> overdueBills) { }
