package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Payment notification as received from GePG, simplified to JSON.
 * The real GePG callback is signed XML; a production adapter verifies the signature and maps it to this record.
 */
public record GepgPaymentNotice(@NotBlank String controlNumber, @NotNull @Positive BigDecimal amount,
                                @NotBlank String receiptNo, String channel, LocalDate paidOn) { }
