package tz.go.tanroads.billing.api;

import java.util.List;

public record SubSourceDto(String code, String name, String sourceCode, String billingUnit, String frequency,
                           int dueDays, String fund, String gfsCode, String gepgCode, boolean refundable,
                           boolean systemGenerated, String status, String createdBy, String approvedBy,
                           List<TariffDto> tariffs) { }
