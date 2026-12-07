package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "sub_source")
public class SubSource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id")
    private RevenueSource source;

    private String code;
    private String name;
    private String billingUnit;
    private String frequency;
    private int dueDays;
    @Enumerated(EnumType.STRING) private Fund fund;
    private String gfsCode;
    private String gepgCode;
    private boolean refundable;
    private boolean systemGenerated;
    @Enumerated(EnumType.STRING) private SubSourceStatus status;
    private String createdBy;
    private String approvedBy;

    @OneToMany(mappedBy = "subSource", cascade = CascadeType.ALL)
    @OrderBy("versionNo")
    private List<TariffVersion> tariffs = new ArrayList<>();

    /** The approved tariff version in force on a date; the latest one wins if ranges overlap. */
    public Optional<TariffVersion> tariffOn(LocalDate date) {
        return tariffs.stream()
                .filter(t -> t.getStatus() == ApprovalStatus.APPROVED)
                .filter(t -> !t.getEffectiveFrom().isAfter(date))
                .filter(t -> t.getEffectiveTo() == null || !t.getEffectiveTo().isBefore(date))
                .reduce((a, b) -> b);
    }

    public void addTariff(TariffVersion t) { t.setSubSource(this); tariffs.add(t); }

    public Long getId() { return id; }
    public RevenueSource getSource() { return source; }
    public void setSource(RevenueSource source) { this.source = source; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBillingUnit() { return billingUnit; }
    public void setBillingUnit(String billingUnit) { this.billingUnit = billingUnit; }
    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }
    public int getDueDays() { return dueDays; }
    public void setDueDays(int dueDays) { this.dueDays = dueDays; }
    public Fund getFund() { return fund; }
    public void setFund(Fund fund) { this.fund = fund; }
    public String getGfsCode() { return gfsCode; }
    public void setGfsCode(String gfsCode) { this.gfsCode = gfsCode; }
    public String getGepgCode() { return gepgCode; }
    public void setGepgCode(String gepgCode) { this.gepgCode = gepgCode; }
    public boolean isRefundable() { return refundable; }
    public void setRefundable(boolean refundable) { this.refundable = refundable; }
    public boolean isSystemGenerated() { return systemGenerated; }
    public void setSystemGenerated(boolean systemGenerated) { this.systemGenerated = systemGenerated; }
    public SubSourceStatus getStatus() { return status; }
    public void setStatus(SubSourceStatus status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public List<TariffVersion> getTariffs() { return tariffs; }
}
