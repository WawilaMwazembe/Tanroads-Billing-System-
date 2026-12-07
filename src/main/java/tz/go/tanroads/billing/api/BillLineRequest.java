package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record BillLineRequest(@NotBlank String subSourceCode, @NotBlank String rateClass,
                              @NotNull @Positive BigDecimal quantity, String description) { }
