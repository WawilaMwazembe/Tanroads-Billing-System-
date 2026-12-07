package tz.go.tanroads.billing.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * A charge sent by a source system such as the weighbridge.
 * externalRef is the source systems own unique reference (e.g. weighbridge ticket number):
 * sending the same externalRef again returns the existing bill instead of creating a new one.
 */
public record ChargeRequest(@NotBlank @Size(max = 80) String externalRef, @NotNull @Valid PayerDto payer,
                            LocalDate chargeDate, @Size(max = 80) String itemRef,
                            @NotEmpty List<@Valid BillLineRequest> lines) { }
