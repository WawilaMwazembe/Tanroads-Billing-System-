package tz.go.tanroads.billing.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.GepgPaymentNotice;
import tz.go.tanroads.billing.api.PaymentDto;
import tz.go.tanroads.billing.domain.Bill;
import tz.go.tanroads.billing.domain.Payment;
import tz.go.tanroads.billing.domain.IntegrationEventType;
import tz.go.tanroads.billing.domain.ReconStatus;
import tz.go.tanroads.billing.integration.IntegrationEventService;
import tz.go.tanroads.billing.repo.BillRepository;
import tz.go.tanroads.billing.repo.PaymentRepository;

@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final BillRepository bills;
    private final AuditService audit;
    private final IntegrationEventService events;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, BillRepository bills, AuditService audit,
                          IntegrationEventService events, Clock clock) {
        this.payments = payments; this.bills = bills; this.audit = audit; this.events = events; this.clock = clock;
    }

    /** Records a GePG payment notification. Idempotent on the GePG receipt number, since GePG may resend. */
    @Transactional
    public PaymentDto recordGepgPayment(GepgPaymentNotice n, String source) {
        var existing = payments.findByReceiptNo(n.receiptNo());
        if (existing.isPresent()) return Mapper.payment(existing.get());
        Bill bill = bills.findByControlNumber(n.controlNumber())
                .orElseThrow(() -> new NotFoundException("No bill with control number " + n.controlNumber()));
        if (bill.isCancelled()) throw new BusinessRuleException("Bill " + bill.getBillNo() + " is cancelled");

        Payment p = new Payment();
        p.setReceiptNo(n.receiptNo());
        p.setBill(bill);
        p.setControlNumber(n.controlNumber());
        p.setAmount(n.amount());
        p.setPaidOn(n.paidOn() != null ? n.paidOn() : LocalDate.now(clock));
        p.setChannel(n.channel());
        payments.save(p);
        bill.getPayments().add(p);
        events.enqueue(bill, IntegrationEventType.PAYMENT_RECEIVED, p);   // tells the weighbridge it can release the vehicle
        audit.log(source, "PAYMENT_RECEIVED", "Bill", bill.getBillNo(), n.receiptNo() + " " + n.amount());
        return Mapper.payment(p);
    }

    /** Test helper standing in for a real payer: pays the balance (or a given amount) through the callback path. */
    @Transactional
    public PaymentDto simulate(String billNo, BigDecimal amount, String channel, String user) {
        Bill bill = bills.findByBillNo(billNo).orElseThrow(() -> new NotFoundException("Bill " + billNo + " not found"));
        BigDecimal balance = bill.balance();
        if (balance.signum() <= 0) throw new BusinessRuleException("Bill is already paid");
        BigDecimal pay = amount == null ? balance : amount.min(balance);
        String receipt = "SIM" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        return recordGepgPayment(new GepgPaymentNotice(bill.getControlNumber(), pay, receipt,
                channel == null ? "Mobile money (simulated)" : channel, LocalDate.now(clock)), user);
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> list() {
        return payments.findAllByOrderByPaidOnDescIdDesc().stream().map(Mapper::payment).toList();
    }

    /**
     * Marks unmatched payments as reconciled. Production: match each payment to a line in the
     * bank statement file by receipt or control number, and leave the rest in the exceptions queue.
     */
    @Transactional
    public int reconcileAll(String user) {
        List<Payment> open = payments.findByReconStatus(ReconStatus.UNMATCHED);
        open.forEach(p -> p.setReconStatus(ReconStatus.RECONCILED));
        audit.log(user, "RECONCILED", "Payment", null, open.size() + " payment(s)");
        return open.size();
    }
}
