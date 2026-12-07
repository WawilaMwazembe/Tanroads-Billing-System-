package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BillDto(String billNo, String controlNumber, CustomerDto customer, LocalDate billDate,
                      LocalDate dueDate, String itemRef, BigDecimal total, BigDecimal paid, BigDecimal balance,
                      String status, int reminderCount, LocalDate lastReminderOn, String createdBy,
                      String cancelReason, long daysOverdue, String sourceSystem, String externalRef, List<BillLineDto> lines, List<PaymentDto> payments) { }
