package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String receiptNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id")
    private Bill bill;

    private String controlNumber;
    private BigDecimal amount;
    private LocalDate paidOn;
    private String channel;
    @Enumerated(EnumType.STRING) private ReconStatus reconStatus = ReconStatus.UNMATCHED;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public Bill getBill() { return bill; }
    public void setBill(Bill bill) { this.bill = bill; }
    public String getControlNumber() { return controlNumber; }
    public void setControlNumber(String controlNumber) { this.controlNumber = controlNumber; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDate getPaidOn() { return paidOn; }
    public void setPaidOn(LocalDate paidOn) { this.paidOn = paidOn; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public ReconStatus getReconStatus() { return reconStatus; }
    public void setReconStatus(ReconStatus reconStatus) { this.reconStatus = reconStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
