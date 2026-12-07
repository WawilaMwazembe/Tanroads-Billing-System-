package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record RateDto(@NotBlank String rateClass, @NotNull @PositiveOrZero BigDecimal unitRate) { }
