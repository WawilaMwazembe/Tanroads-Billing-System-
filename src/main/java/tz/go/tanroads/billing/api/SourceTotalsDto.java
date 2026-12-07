package tz.go.tanroads.billing.api;

import java.math.BigDecimal;

public record SourceTotalsDto(String code, String name, BigDecimal billed, BigDecimal collected) { }
