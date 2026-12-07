package tz.go.tanroads.billing.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.*;
import tz.go.tanroads.billing.gepg.GepgClient;
import tz.go.tanroads.billing.integration.IntegrationEventService;
import tz.go.tanroads.billing.repo.BillRepository;
import tz.go.tanroads.billing.repo.CustomerRepository;
import tz.go.tanroads.billing.repo.SubSourceRepository;

/** Raises bills priced from the tariff in force, gets GePG control numbers, and handles reminders and penalties. */
@Service
public class BillingService {
    static final String PENALTY_SUB_SOURCE = "AL-03";
    static final String AXLE_LOAD_SOURCE = "AL";

    private final BillRepository bills;
    private final CustomerRepository customers;
    private final SubSourceRepository subSources;
    private final GepgClient gepg;
    private final AuditService audit;
    private final IntegrationEventService events;
    private final Clock clock;

    public BillingService(BillRepository bills, CustomerRepository customers, SubSourceRepository subSources,
                          GepgClient gepg, AuditService audit, IntegrationEventService events, Clock clock) {
        this.bills = bills; this.customers = customers; this.subSources = subSources;
        this.gepg = gepg; this.audit = audit; this.events = events; this.clock = clock;
    }

    @Transactional
    public BillDto createBill(BillRequest req, String user) {
        return Mapper.bill(issue(req, user, null, null), today());
    }

    /**
     * Prices and issues a bill. source/externalRef are set when the charge came from another system
     * (e.g. the weighbridge) through the integration API; both are null for bills raised in this system.
     */
    @Transactional
    public Bill issue(BillRequest req, String user, SourceSystem source, String externalRef) {
        LocalDate today = today();
        Customer customer = customers.findById(req.customerId())
                .orElseThrow(() -> new NotFoundException("Customer " + req.customerId() + " not found"));
        LocalDate billDate = req.billDate() != null ? req.billDate() : today;
        if (billDate.isAfter(today)) throw new BusinessRuleException("Bill date cannot be in the future");

        Bill bill = new Bill();
        bill.setCustomer(customer);
        bill.setBillDate(billDate);
        bill.setItemRef(req.itemRef() == null || req.itemRef().isBlank() ? null : req.itemRef().trim());
        bill.setCreatedBy(user);
        bill.setSourceSystem(source);
        bill.setExternalRef(externalRef);

        int dueDays = 0;
        for (BillLineRequest lr : req.lines()) {
            SubSource sub = subSources.findByCode(lr.subSourceCode())
                    .orElseThrow(() -> new NotFoundException("Sub-source " + lr.subSourceCode() + " not found"));
            if (sub.getStatus() != SubSourceStatus.ACTIVE)
                throw new BusinessRuleException(sub.getCode() + " is " + sub.getStatus() + " and cannot be billed");
            if (sub.isSystemGenerated())
                throw new BusinessRuleException(sub.getCode() + " is added by the system, not billed directly");
            TariffVersion tariff = sub.tariffOn(billDate).orElseThrow(() -> new BusinessRuleException(
                    "No approved tariff for " + sub.getCode() + " on " + billDate));
            RateLine rate = tariff.rate(lr.rateClass()).orElseThrow(() -> new BusinessRuleException(
                    "Rate class '" + lr.rateClass() + "' is not in " + sub.getCode() + " v" + tariff.getVersionNo()));
            bill.addLine(line(sub, tariff, rate.getRateClass(), lr.quantity(), rate.getUnitRate(),
                    rate.getUnitRate().multiply(lr.quantity()),
                    lr.description() == null || lr.description().isBlank() ? sub.getName() : lr.description().trim()));
            dueDays = Math.max(dueDays, sub.getDueDays());
        }
        bill.setDueDate(billDate.plusDays(dueDays));
        bill.recalculateTotal();
        bills.saveAndFlush(bill);

        bill.setBillNo(String.format("TRB-%d-%06d", billDate.getYear(), bill.getId()));
        bill.setControlNumber(gepg.requestControlNumber(bill));
        audit.log(user, "BILL_ISSUED", "Bill", bill.getBillNo(),
                "Control " + bill.getControlNumber() + ", total " + bill.getTotalAmount());
        return bill;
    }

    @Transactional(readOnly = true)
    public List<BillSummaryDto> list(BillStatus filter) {
        LocalDate today = today();
        return bills.findAllByOrderByBillDateDescIdDesc().stream()
                .filter(b -> filter == null || b.status(today) == filter)
                .map(b -> Mapper.billSummary(b, today)).toList();
    }

    @Transactional(readOnly = true)
    public BillDto get(String billNo) { return Mapper.bill(find(billNo), today()); }

    @Transactional
    public BillDto sendReminder(String billNo, String user) {
        Bill b = find(billNo);
        BillStatus s = b.status(today());
        if (s == BillStatus.PAID || s == BillStatus.CANCELLED)
            throw new BusinessRuleException("No reminder needed: bill is " + s);
        b.setReminderCount(b.getReminderCount() + 1);
        b.setLastReminderOn(today());
        // Production: hand the message to the SMS gateway here.
        audit.log(user, "REMINDER_SENT", "Bill", billNo, "SMS to " + b.getCustomer().getPhone());
        return Mapper.bill(b, today());
    }

    /**
     * Adds the AL-03 late-payment penalty to an overdue axle-load bill:
     * rate % of the unpaid overload amount for each started month past the due date. Applied once per bill.
     */
    @Transactional
    public BillDto applyLatePenalty(String billNo, String user) {
        LocalDate today = today();
        Bill b = find(billNo);
        if (b.status(today) != BillStatus.OVERDUE) throw new BusinessRuleException("Bill is not overdue");
        if (b.getLines().stream().anyMatch(l -> l.getSubSource().getCode().equals(PENALTY_SUB_SOURCE)))
            throw new BusinessRuleException("A late penalty has already been applied to this bill");
        BigDecimal overloadAmount = b.getLines().stream()
                .filter(l -> l.getSubSource().getSource().getCode().equals(AXLE_LOAD_SOURCE))
                .map(BillLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (overloadAmount.signum() == 0)
            throw new BusinessRuleException("Late penalty AL-03 applies to axle load bills only");

        SubSource penalty = subSources.findByCode(PENALTY_SUB_SOURCE)
                .orElseThrow(() -> new NotFoundException("Sub-source " + PENALTY_SUB_SOURCE + " not found"));
        if (penalty.getStatus() != SubSourceStatus.ACTIVE)
            throw new BusinessRuleException(PENALTY_SUB_SOURCE + " is not active");
        TariffVersion tariff = penalty.tariffOn(today)
                .orElseThrow(() -> new BusinessRuleException("No approved tariff for " + PENALTY_SUB_SOURCE));
        RateLine rate = tariff.getRates().get(0);

        BigDecimal unpaid = overloadAmount.subtract(b.paidAmount()).max(BigDecimal.ZERO);
        long days = ChronoUnit.DAYS.between(b.getDueDate(), today);
        BigDecimal months = BigDecimal.valueOf(Math.max(1, (days + 29) / 30));
        BigDecimal amount = unpaid.multiply(rate.getUnitRate()).multiply(months)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        b.addLine(line(penalty, tariff, rate.getRateClass(), months, rate.getUnitRate(), amount,
                rate.getUnitRate().stripTrailingZeros().toPlainString() + "% x " + months + " month(s) on unpaid "
                        + unpaid.setScale(0, RoundingMode.HALF_UP).toPlainString()));
        b.recalculateTotal();
        gepg.updateBill(b);
        events.enqueue(b, IntegrationEventType.BILL_UPDATED, null);
        audit.log(user, "PENALTY_APPLIED", "Bill", billNo, "AL-03 amount " + amount);
        return Mapper.bill(b, today);
    }

    @Transactional
    public BillDto cancel(String billNo, String reason, String user) {
        Bill b = find(billNo);
        if (b.isCancelled()) throw new BusinessRuleException("Bill is already cancelled");
        if (!b.getPayments().isEmpty())
            throw new BusinessRuleException("Bill has payments; issue a credit note or refund instead");
        if (user.equals(b.getCreatedBy()))
            throw new BusinessRuleException("Maker-checker: the officer who issued the bill cannot cancel it");
        b.setCancelled(true);
        b.setCancelReason(reason.trim());
        gepg.cancelBill(b);
        events.enqueue(b, IntegrationEventType.BILL_CANCELLED, null);
        audit.log(user, "BILL_CANCELLED", "Bill", billNo, reason);
        return Mapper.bill(b, today());
    }

    private BillLine line(SubSource sub, TariffVersion tariff, String rateClass, BigDecimal qty, BigDecimal unitRate,
                          BigDecimal amount, String description) {
        BillLine l = new BillLine();
        l.setSubSource(sub);
        l.setTariffVersion(tariff);
        l.setRateClass(rateClass);
        l.setQuantity(qty);
        l.setUnitRate(unitRate);
        l.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        l.setDescription(description.length() > 255 ? description.substring(0, 255) : description);
        return l;
    }

    Bill find(String billNo) {
        return bills.findByBillNo(billNo).orElseThrow(() -> new NotFoundException("Bill " + billNo + " not found"));
    }

    private LocalDate today() { return LocalDate.now(clock); }
}
