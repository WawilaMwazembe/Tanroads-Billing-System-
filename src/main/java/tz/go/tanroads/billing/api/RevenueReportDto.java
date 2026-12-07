package tz.go.tanroads.billing.api;

import java.util.List;

public record RevenueReportDto(List<ReportRowDto> sources, ReportRowDto total, List<FundRowDto> roadsFund) { }
