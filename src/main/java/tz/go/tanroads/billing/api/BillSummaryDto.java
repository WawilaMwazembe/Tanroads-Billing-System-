package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BillSummaryDto(String billNo, String controlNumber, String customerName, List<String> subSourceCodes,
                             LocalDate billDate, LocalDate dueDate, BigDecimal total, BigDecimal balance,
                             String status, String sourceSystem) { }
