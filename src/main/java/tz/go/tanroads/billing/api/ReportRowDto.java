package tz.go.tanroads.billing.api;

import java.math.BigDecimal;
import java.util.List;

public record ReportRowDto(String code, String name, BigDecimal billed, BigDecimal collected,
                           BigDecimal current, BigDecimal days31to90, BigDecimal days91to180,
                           BigDecimal over180, List<ReportRowDto> children) { }
