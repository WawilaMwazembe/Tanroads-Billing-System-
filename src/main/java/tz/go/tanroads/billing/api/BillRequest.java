package tz.go.tanroads.billing.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record BillRequest(@NotNull Long customerId, LocalDate billDate, String itemRef,
                          @NotEmpty List<@Valid BillLineRequest> lines) { }
