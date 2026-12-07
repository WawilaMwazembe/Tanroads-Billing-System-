package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotBlank;

public record CancelRequest(@NotBlank String reason) { }
