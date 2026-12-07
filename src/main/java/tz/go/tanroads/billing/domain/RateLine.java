package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rate_line")
public class RateLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tariff_version_id")
    private TariffVersion tariffVersion;

    private String rateClass;
    private BigDecimal unitRate;

    public RateLine() { }
    public RateLine(String rateClass, BigDecimal unitRate) { this.rateClass = rateClass; this.unitRate = unitRate; }

    public Long getId() { return id; }
    public TariffVersion getTariffVersion() { return tariffVersion; }
    public void setTariffVersion(TariffVersion tariffVersion) { this.tariffVersion = tariffVersion; }
    public String getRateClass() { return rateClass; }
    public void setRateClass(String rateClass) { this.rateClass = rateClass; }
    public BigDecimal getUnitRate() { return unitRate; }
    public void setUnitRate(BigDecimal unitRate) { this.unitRate = unitRate; }
}
