package tz.go.tanroads.billing.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tz.go.tanroads.billing.api.DashboardDto;
import tz.go.tanroads.billing.api.RevenueReportDto;
import tz.go.tanroads.billing.service.ReportService;

@RestController
@RequestMapping("/api")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) { this.reports = reports; }

    @GetMapping("/dashboard")
    DashboardDto dashboard() { return reports.dashboard(); }

    @GetMapping("/reports/revenue")
    RevenueReportDto revenue() { return reports.revenue(); }
}
