package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotNull;
import tz.go.tanroads.billing.domain.SubSourceStatus;

public record StatusChangeRequest(@NotNull SubSourceStatus status) { }
