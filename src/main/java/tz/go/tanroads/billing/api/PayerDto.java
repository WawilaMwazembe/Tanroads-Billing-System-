package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The person or company who must pay. Looked up by TIN; created if new. */
public record PayerDto(@NotBlank @Size(max = 20) String tin, @NotBlank @Size(max = 160) String name,
                       String customerType, String region, String phone, @Email String email) { }
