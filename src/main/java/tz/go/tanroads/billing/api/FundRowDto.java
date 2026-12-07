package tz.go.tanroads.billing.api;

import java.math.BigDecimal;

public record FundRowDto(String code, String name, BigDecimal collected) { }
