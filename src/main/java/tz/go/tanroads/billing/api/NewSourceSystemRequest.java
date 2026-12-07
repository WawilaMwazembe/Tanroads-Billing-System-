package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record NewSourceSystemRequest(@NotBlank @Pattern(regexp = "[A-Z0-9_-]{2,20}") String code,
                                     @NotBlank String name, String callbackUrl,
                                     @NotEmpty List<String> allowedSubSources) { }
