package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "bill_line")
public class BillLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id")
    private Bill bill;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_source_id")
    private SubSource subSource;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tariff_version_id")
    private TariffVersion tariffVersion;

    private String rateClass;
    private String description;
    private BigDecimal quantity;
    private BigDecimal unitRate;
    private BigDecimal amount;

    public Long getId() { return id; }
    public Bill getBill() { return bill; }
    public void setBill(Bill bill) { this.bill = bill; }
    public SubSource getSubSource() { return subSource; }
    public void setSubSource(SubSource subSource) { this.subSource = subSource; }
    public TariffVersion getTariffVersion() { return tariffVersion; }
    public void setTariffVersion(TariffVersion tariffVersion) { this.tariffVersion = tariffVersion; }
    public String getRateClass() { return rateClass; }
    public void setRateClass(String rateClass) { this.rateClass = rateClass; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitRate() { return unitRate; }
    public void setUnitRate(BigDecimal unitRate) { this.unitRate = unitRate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
