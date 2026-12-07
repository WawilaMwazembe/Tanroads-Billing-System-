package tz.go.tanroads.billing.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record NewCustomerRequest(@NotBlank String tin, @NotBlank String name, @NotBlank String customerType,
                                 String region, String phone, @Email String email) { }
