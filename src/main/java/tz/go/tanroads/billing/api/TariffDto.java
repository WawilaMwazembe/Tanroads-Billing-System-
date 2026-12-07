package tz.go.tanroads.billing.api;

import java.time.LocalDate;
import java.util.List;

public record TariffDto(int versionNo, String legalBasis, LocalDate effectiveFrom, LocalDate effectiveTo,
                        String status, String createdBy, String approvedBy, List<RateDto> rates) { }
