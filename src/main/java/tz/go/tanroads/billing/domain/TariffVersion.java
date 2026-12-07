package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "tariff_version")
public class TariffVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_source_id")
    private SubSource subSource;

    private int versionNo;
    private String legalBasis;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    @Enumerated(EnumType.STRING) private ApprovalStatus status;
    private String createdBy;
    private String approvedBy;

    @OneToMany(mappedBy = "tariffVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<RateLine> rates = new ArrayList<>();

    public Optional<RateLine> rate(String rateClass) {
        return rates.stream().filter(r -> r.getRateClass().equalsIgnoreCase(rateClass)).findFirst();
    }

    public void addRate(RateLine r) { r.setTariffVersion(this); rates.add(r); }

    public Long getId() { return id; }
    public SubSource getSubSource() { return subSource; }
    public void setSubSource(SubSource subSource) { this.subSource = subSource; }
    public int getVersionNo() { return versionNo; }
    public void setVersionNo(int versionNo) { this.versionNo = versionNo; }
    public String getLegalBasis() { return legalBasis; }
    public void setLegalBasis(String legalBasis) { this.legalBasis = legalBasis; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public ApprovalStatus getStatus() { return status; }
    public void setStatus(ApprovalStatus status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public List<RateLine> getRates() { return rates; }
}
