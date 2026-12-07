package tz.go.tanroads.billing.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import tz.go.tanroads.billing.domain.Fund;

public record NewSubSourceRequest(@NotBlank String name, @NotBlank String billingUnit, @NotBlank String frequency,
                                  @Min(0) int dueDays, @NotNull Fund fund, @NotBlank String legalBasis,
                                  LocalDate effectiveFrom, boolean refundable,
                                  @NotEmpty List<@Valid RateDto> rates) { }
