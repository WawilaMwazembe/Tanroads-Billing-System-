package tz.go.tanroads.billing.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.*;
import tz.go.tanroads.billing.repo.BillRepository;
import tz.go.tanroads.billing.repo.PaymentRepository;
import tz.go.tanroads.billing.repo.RevenueSourceRepository;

/**
 * Dashboard and revenue reports by source and sub-source.
 * A part payment is spread over a bill's lines in proportion to their amounts.
 */
@Service
public class ReportService {
    private final BillRepository bills;
    private final PaymentRepository payments;
    private final RevenueSourceRepository sources;
    private final Clock clock;

    public ReportService(BillRepository bills, PaymentRepository payments, RevenueSourceRepository sources, Clock clock) {
        this.bills = bills; this.payments = payments; this.sources = sources; this.clock = clock;
    }

    /** Tanzania's government financial year runs 1 July to 30 June. */
    static LocalDate fyStart(LocalDate d) {
        return LocalDate.of(d.getMonthValue() >= 7 ? d.getYear() : d.getYear() - 1, 7, 1);
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard() {
        LocalDate today = LocalDate.now(clock);
        LocalDate fy = fyStart(today);
        List<Bill> all = bills.findAllByOrderByBillDateDescIdDesc().stream().filter(b -> !b.isCancelled()).toList();
        List<Bill> fyBills = all.stream().filter(b -> !b.getBillDate().isBefore(fy)).toList();
        List<Payment> fyPayments = payments.findAllByOrderByPaidOnDescIdDesc().stream()
                .filter(p -> !p.getPaidOn().isBefore(fy)).toList();

        BigDecimal billed = sum(fyBills.stream().map(Bill::getTotalAmount));
        BigDecimal collected = sum(fyPayments.stream().map(Payment::getAmount));
        BigDecimal outstanding = sum(all.stream().map(b -> b.balance().max(BigDecimal.ZERO)));
        List<Bill> overdue = all.stream().filter(b -> b.status(today) == BillStatus.OVERDUE).toList();

        Map<String, BigDecimal[]> bySource = new LinkedHashMap<>();
        for (Bill b : fyBills) {
            for (Map.Entry<BillLine, BigDecimal> e : allocate(b).entrySet()) {
                String src = e.getKey().getSubSource().getSource().getCode();
                BigDecimal[] t = bySource.computeIfAbsent(src, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                t[0] = t[0].add(e.getKey().getAmount());
                t[1] = t[1].add(e.getValue());
            }
        }
        List<SourceTotalsDto> totals = sources.findAllByOrderByIdAsc().stream()
                .map(s -> {
                    BigDecimal[] t = bySource.getOrDefault(s.getCode(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                    return new SourceTotalsDto(s.getCode(), s.getName(), t[0], t[1].setScale(2, RoundingMode.HALF_UP));
                })
                .sorted(Comparator.comparing(SourceTotalsDto::billed).reversed()).toList();

        return new DashboardDto(today, fy, collected, billed, outstanding, fyBills.size(), fyPayments.size(),
                overdue.size(), sum(overdue.stream().map(b -> b.balance().max(BigDecimal.ZERO))), totals,
                fyPayments.stream().limit(6).map(Mapper::payment).toList(),
                overdue.stream().map(b -> Mapper.billSummary(b, today)).toList());
    }

    @Transactional(readOnly = true)
    public RevenueReportDto revenue() {
        LocalDate today = LocalDate.now(clock);
        // per sub-source: billed, collected, current, 31-90, 91-180, 180+
        Map<String, BigDecimal[]> agg = new HashMap<>();
        for (Bill b : bills.findAll()) {
            if (b.isCancelled()) continue;
            long age = b.status(today) == BillStatus.OVERDUE ? ChronoUnit.DAYS.between(b.getDueDate(), today) : 0;
            int bucket = age <= 30 ? 2 : age <= 90 ? 3 : age <= 180 ? 4 : 5;
            for (Map.Entry<BillLine, BigDecimal> e : allocate(b).entrySet()) {
                BigDecimal[] a = agg.computeIfAbsent(e.getKey().getSubSource().getCode(), k -> zeros());
                BigDecimal amount = e.getKey().getAmount();
                a[0] = a[0].add(amount);
                a[1] = a[1].add(e.getValue());
                BigDecimal open = amount.subtract(e.getValue());
                if (open.signum() > 0) a[bucket] = a[bucket].add(open);
            }
        }
        List<ReportRowDto> rows = new ArrayList<>();
        BigDecimal[] grand = zeros();
        List<FundRowDto> roadsFund = new ArrayList<>();
        for (RevenueSource s : sources.findAllByOrderByIdAsc()) {
            BigDecimal[] total = zeros();
            List<ReportRowDto> children = new ArrayList<>();
            for (SubSource sub : s.getSubSources()) {
                BigDecimal[] a = agg.get(sub.getCode());
                if (a == null) continue;
                children.add(row(sub.getCode(), sub.getName(), a, List.of()));
                for (int i = 0; i < 6; i++) total[i] = total[i].add(a[i]);
                if (sub.getFund() == Fund.ROADS_FUND)
                    roadsFund.add(new FundRowDto(sub.getCode(), sub.getName(), a[1].setScale(2, RoundingMode.HALF_UP)));
            }
            for (int i = 0; i < 6; i++) grand[i] = grand[i].add(total[i]);
            rows.add(row(s.getCode(), s.getName(), total, children));
        }
        return new RevenueReportDto(rows, row("ALL", "All sources", grand, List.of()), roadsFund);
    }

    /** Collected amount per bill line: payments up to the bill total, shared by line amount. */
    static Map<BillLine, BigDecimal> allocate(Bill b) {
        Map<BillLine, BigDecimal> out = new LinkedHashMap<>();
        BigDecimal total = b.getTotalAmount();
        BigDecimal paid = b.paidAmount().min(total);
        for (BillLine l : b.getLines()) {
            BigDecimal share = total.signum() == 0 ? BigDecimal.ZERO
                    : paid.multiply(l.getAmount()).divide(total, 6, RoundingMode.HALF_UP);
            out.put(l, share);
        }
        return out;
    }

    private static ReportRowDto row(String code, String name, BigDecimal[] a, List<ReportRowDto> children) {
        BigDecimal[] r = Arrays.stream(a).map(x -> x.setScale(2, RoundingMode.HALF_UP)).toArray(BigDecimal[]::new);
        return new ReportRowDto(code, name, r[0], r[1], r[2], r[3], r[4], r[5], children);
    }

    private static BigDecimal[] zeros() {
        BigDecimal[] z = new BigDecimal[6];
        Arrays.fill(z, BigDecimal.ZERO);
        return z;
    }

    private static BigDecimal sum(java.util.stream.Stream<BigDecimal> s) {
        return s.reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
