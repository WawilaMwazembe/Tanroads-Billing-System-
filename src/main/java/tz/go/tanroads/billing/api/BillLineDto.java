package tz.go.tanroads.billing.api;

import java.math.BigDecimal;

public record BillLineDto(String subSourceCode, String subSourceName, String billingUnit, String gfsCode,
                          String fund, String rateClass, String description, BigDecimal quantity,
                          BigDecimal unitRate, BigDecimal amount, int tariffVersion, String legalBasis) { }
