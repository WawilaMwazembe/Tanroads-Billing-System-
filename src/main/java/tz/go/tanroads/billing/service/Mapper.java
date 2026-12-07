package tz.go.tanroads.billing.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.*;

/** Entity to DTO mapping. Call inside a transaction so lazy relations can load. */
public final class Mapper {
    private Mapper() { }

    public static RateDto rate(RateLine r) { return new RateDto(r.getRateClass(), r.getUnitRate()); }

    public static TariffDto tariff(TariffVersion t) {
        return new TariffDto(t.getVersionNo(), t.getLegalBasis(), t.getEffectiveFrom(), t.getEffectiveTo(),
                t.getStatus().name(), t.getCreatedBy(), t.getApprovedBy(),
                t.getRates().stream().map(Mapper::rate).toList());
    }

    public static SubSourceDto subSource(SubSource s) {
        return new SubSourceDto(s.getCode(), s.getName(), s.getSource().getCode(), s.getBillingUnit(),
                s.getFrequency(), s.getDueDays(), s.getFund().name(), s.getGfsCode(), s.getGepgCode(),
                s.isRefundable(), s.isSystemGenerated(), s.getStatus().name(), s.getCreatedBy(),
                s.getApprovedBy(), s.getTariffs().stream().map(Mapper::tariff).toList());
    }

    public static SourceDto source(RevenueSource r) {
        return new SourceDto(r.getCode(), r.getName(), r.getSubSources().stream().map(Mapper::subSource).toList());
    }

    public static CustomerDto customer(Customer c) {
        return new CustomerDto(c.getId(), c.getTin(), c.getName(), c.getCustomerType(), c.getRegion(),
                c.getPhone(), c.getEmail());
    }

    public static PaymentDto payment(Payment p) {
        return new PaymentDto(p.getReceiptNo(), p.getControlNumber(), p.getBill().getBillNo(),
                p.getBill().getCustomer().getName(), p.getAmount(), p.getPaidOn(), p.getChannel(),
                p.getReconStatus().name());
    }

    public static BillLineDto line(BillLine l) {
        SubSource s = l.getSubSource();
        TariffVersion t = l.getTariffVersion();
        return new BillLineDto(s.getCode(), s.getName(), s.getBillingUnit(), s.getGfsCode(), s.getFund().name(),
                l.getRateClass(), l.getDescription(), l.getQuantity(), l.getUnitRate(), l.getAmount(),
                t.getVersionNo(), t.getLegalBasis());
    }

    public static BillSummaryDto billSummary(Bill b, LocalDate today) {
        List<String> codes = b.getLines().stream().map(l -> l.getSubSource().getCode()).distinct().toList();
        return new BillSummaryDto(b.getBillNo(), b.getControlNumber(), b.getCustomer().getName(), codes,
                b.getBillDate(), b.getDueDate(), b.getTotalAmount(), b.balance().max(java.math.BigDecimal.ZERO),
                b.status(today).name(), b.getSourceSystem() == null ? null : b.getSourceSystem().getCode());
    }

    public static BillDto bill(Bill b, LocalDate today) {
        BillStatus status = b.status(today);
        long overdue = status == BillStatus.OVERDUE ? ChronoUnit.DAYS.between(b.getDueDate(), today) : 0;
        return new BillDto(b.getBillNo(), b.getControlNumber(), customer(b.getCustomer()), b.getBillDate(),
                b.getDueDate(), b.getItemRef(), b.getTotalAmount(), b.paidAmount(),
                b.balance().max(java.math.BigDecimal.ZERO), status.name(), b.getReminderCount(),
                b.getLastReminderOn(), b.getCreatedBy(), b.getCancelReason(), overdue,
                b.getSourceSystem() == null ? null : b.getSourceSystem().getName() + " (" + b.getSourceSystem().getCode() + ")",
                b.getExternalRef(),
                b.getLines().stream().map(Mapper::line).toList(),
                b.getPayments().stream().map(Mapper::payment).toList());
    }

    public static SourceSystemDto sourceSystem(SourceSystem s, long pending, long failed) {
        return new SourceSystemDto(s.getCode(), s.getName(), s.getCallbackUrl(), s.allowedList(), s.isActive(),
                s.getCreatedBy(), s.getCreatedAt(), pending, failed);
    }

    public static IntegrationEventDto event(IntegrationEvent e) {
        return new IntegrationEventDto(e.getId(), e.getSourceSystem().getCode(), e.getBill().getBillNo(),
                e.getBill().getExternalRef(), e.getEventType().name(), e.getStatus().name(), e.getAttempts(),
                e.getNextAttemptAt(), e.getLastError(), e.getCreatedAt(), e.getDeliveredAt());
    }
}
