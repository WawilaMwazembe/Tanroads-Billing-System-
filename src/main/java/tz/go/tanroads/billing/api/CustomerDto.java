package tz.go.tanroads.billing.api;

public record CustomerDto(Long id, String tin, String name, String customerType, String region,
                          String phone, String email) { }
