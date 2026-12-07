package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "bill")
public class Bill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String billNo;
    private String controlNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    private LocalDate billDate;
    private LocalDate dueDate;
    private String itemRef;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private boolean cancelled;
    private String cancelReason;
    private int reminderCount;
    private LocalDate lastReminderOn;
    private String createdBy;
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Set when the bill was raised by an external system (e.g. the weighbridge) through the integration API. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_system_id")
    private SourceSystem sourceSystem;

    /** The source system's own reference, e.g. the weighbridge ticket number. Unique per source system. */
    private String externalRef;

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<BillLine> lines = new ArrayList<>();

    @OneToMany(mappedBy = "bill")
    @OrderBy("paidOn, id")
    private List<Payment> payments = new ArrayList<>();

    public void addLine(BillLine line) { line.setBill(this); lines.add(line); }

    public void recalculateTotal() {
        totalAmount = lines.stream().map(BillLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal paidAmount() {
        return payments.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal balance() { return totalAmount.subtract(paidAmount()); }

    public BillStatus status(LocalDate today) {
        if (cancelled) return BillStatus.CANCELLED;
        BigDecimal paid = paidAmount();
        if (paid.compareTo(totalAmount) >= 0) return BillStatus.PAID;
        if (dueDate.isBefore(today)) return BillStatus.OVERDUE;
        if (paid.signum() > 0) return BillStatus.PART_PAID;
        return BillStatus.ISSUED;
    }

    public Long getId() { return id; }
    public String getBillNo() { return billNo; }
    public void setBillNo(String billNo) { this.billNo = billNo; }
    public String getControlNumber() { return controlNumber; }
    public void setControlNumber(String controlNumber) { this.controlNumber = controlNumber; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public LocalDate getBillDate() { return billDate; }
    public void setBillDate(LocalDate billDate) { this.billDate = billDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getItemRef() { return itemRef; }
    public void setItemRef(String itemRef) { this.itemRef = itemRef; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public int getReminderCount() { return reminderCount; }
    public void setReminderCount(int reminderCount) { this.reminderCount = reminderCount; }
    public LocalDate getLastReminderOn() { return lastReminderOn; }
    public void setLastReminderOn(LocalDate lastReminderOn) { this.lastReminderOn = lastReminderOn; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public SourceSystem getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(SourceSystem sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getExternalRef() { return externalRef; }
    public void setExternalRef(String externalRef) { this.externalRef = externalRef; }
    public List<BillLine> getLines() { return lines; }
    public List<Payment> getPayments() { return payments; }
}
