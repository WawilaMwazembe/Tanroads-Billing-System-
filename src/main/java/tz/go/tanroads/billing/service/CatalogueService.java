package tz.go.tanroads.billing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.*;
import tz.go.tanroads.billing.repo.RevenueSourceRepository;
import tz.go.tanroads.billing.repo.SubSourceRepository;

/**
 * Revenue sources, sub-sources and tariff versions, with maker-checker approval.
 * Rates are never edited in place: a change is a new tariff version with its own legal basis and start date.
 */
@Service
public class CatalogueService {
    private final RevenueSourceRepository sources;
    private final SubSourceRepository subSources;
    private final AuditService audit;
    private final Clock clock;

    public CatalogueService(RevenueSourceRepository sources, SubSourceRepository subSources,
                            AuditService audit, Clock clock) {
        this.sources = sources; this.subSources = subSources; this.audit = audit; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SourceDto> catalogue() {
        return sources.findAllByOrderByIdAsc().stream().map(Mapper::source).toList();
    }

    @Transactional(readOnly = true)
    public SubSourceDto subSource(String code) { return Mapper.subSource(findSub(code)); }

    @Transactional
    public SubSourceDto createSubSource(String sourceCode, NewSubSourceRequest req, String user) {
        RevenueSource source = sources.findByCode(sourceCode)
                .orElseThrow(() -> new NotFoundException("Revenue source " + sourceCode + " not found"));
        int next = subSources.findBySource(source).stream()
                .mapToInt(s -> Integer.parseInt(s.getCode().substring(s.getCode().indexOf('-') + 1)))
                .max().orElse(0) + 1;
        String code = String.format("%s-%02d", source.getCode(), next);

        SubSource s = new SubSource();
        s.setSource(source);
        s.setCode(code);
        s.setName(req.name().trim());
        s.setBillingUnit(req.billingUnit().trim());
        s.setFrequency(req.frequency().trim());
        s.setDueDays(req.dueDays());
        s.setFund(req.fund());
        s.setGfsCode("TBC");
        s.setGepgCode("TRD-" + code.replace("-", ""));
        s.setRefundable(req.refundable());
        s.setStatus(SubSourceStatus.PENDING_APPROVAL);
        s.setCreatedBy(user);

        TariffVersion t = newVersion(1, req.legalBasis(), req.effectiveFrom() != null ? req.effectiveFrom() : today(),
                req.rates(), user);
        s.addTariff(t);
        source.getSubSources().add(s);
        subSources.save(s);
        audit.log(user, "SUBSOURCE_CREATED", "SubSource", code, s.getName());
        return Mapper.subSource(s);
    }

    @Transactional
    public SubSourceDto approveSubSource(String code, String user) {
        SubSource s = findSub(code);
        if (s.getStatus() != SubSourceStatus.PENDING_APPROVAL)
            throw new BusinessRuleException(code + " is not waiting for approval");
        requireDifferentUser(s.getCreatedBy(), user);
        s.setStatus(SubSourceStatus.ACTIVE);
        s.setApprovedBy(user);
        s.getTariffs().stream().filter(t -> t.getStatus() == ApprovalStatus.PENDING_APPROVAL)
                .forEach(t -> approve(s, t, user));
        audit.log(user, "SUBSOURCE_APPROVED", "SubSource", code, null);
        return Mapper.subSource(s);
    }

    @Transactional
    public SubSourceDto changeStatus(String code, SubSourceStatus target, String user) {
        SubSource s = findSub(code);
        SubSourceStatus from = s.getStatus();
        boolean allowed = switch (from) {
            case ACTIVE -> target == SubSourceStatus.SUSPENDED || target == SubSourceStatus.RETIRED;
            case SUSPENDED -> target == SubSourceStatus.ACTIVE || target == SubSourceStatus.RETIRED;
            default -> false;
        };
        if (!allowed) throw new BusinessRuleException("Cannot change " + code + " from " + from + " to " + target);
        s.setStatus(target);
        audit.log(user, "SUBSOURCE_STATUS", "SubSource", code, from + " -> " + target);
        return Mapper.subSource(s);
    }

    @Transactional
    public SubSourceDto addTariffVersion(String code, NewTariffRequest req, String user) {
        SubSource s = findSub(code);
        if (s.getStatus() == SubSourceStatus.RETIRED) throw new BusinessRuleException(code + " is retired");
        if (req.effectiveFrom().isBefore(today()))
            throw new BusinessRuleException("A new tariff cannot start in the past");
        LocalDate latestStart = s.getTariffs().stream().filter(t -> t.getStatus() == ApprovalStatus.APPROVED)
                .map(TariffVersion::getEffectiveFrom).max(LocalDate::compareTo).orElse(LocalDate.MIN);
        if (!req.effectiveFrom().isAfter(latestStart))
            throw new BusinessRuleException("The new tariff must start after " + latestStart);
        if (s.getTariffs().stream().anyMatch(t -> t.getStatus() == ApprovalStatus.PENDING_APPROVAL))
            throw new BusinessRuleException(code + " already has a tariff version waiting for approval");
        int version = s.getTariffs().stream().mapToInt(TariffVersion::getVersionNo).max().orElse(0) + 1;
        s.addTariff(newVersion(version, req.legalBasis(), req.effectiveFrom(), req.rates(), user));
        audit.log(user, "TARIFF_CREATED", "TariffVersion", code + " v" + version, req.legalBasis());
        return Mapper.subSource(s);
    }

    @Transactional
    public SubSourceDto approveTariff(String code, int versionNo, String user) {
        SubSource s = findSub(code);
        TariffVersion t = s.getTariffs().stream().filter(v -> v.getVersionNo() == versionNo).findFirst()
                .orElseThrow(() -> new NotFoundException(code + " has no tariff version " + versionNo));
        if (t.getStatus() != ApprovalStatus.PENDING_APPROVAL)
            throw new BusinessRuleException(code + " v" + versionNo + " is not waiting for approval");
        if (s.getStatus() == SubSourceStatus.PENDING_APPROVAL)
            throw new BusinessRuleException("Approve the sub-source " + code + " first");
        requireDifferentUser(t.getCreatedBy(), user);
        approve(s, t, user);
        audit.log(user, "TARIFF_APPROVED", "TariffVersion", code + " v" + versionNo, null);
        return Mapper.subSource(s);
    }

    /** Approving a version closes any open earlier version the day before it starts. */
    private void approve(SubSource s, TariffVersion t, String user) {
        s.getTariffs().stream()
                .filter(o -> o != t && o.getStatus() == ApprovalStatus.APPROVED && o.getEffectiveTo() == null
                        && o.getEffectiveFrom().isBefore(t.getEffectiveFrom()))
                .forEach(o -> o.setEffectiveTo(t.getEffectiveFrom().minusDays(1)));
        t.setStatus(ApprovalStatus.APPROVED);
        t.setApprovedBy(user);
    }

    private TariffVersion newVersion(int no, String legalBasis, LocalDate from, List<RateDto> rates, String user) {
        long distinct = rates.stream().map(r -> r.rateClass().trim().toLowerCase()).distinct().count();
        if (distinct != rates.size()) throw new BusinessRuleException("Rate classes must be unique");
        TariffVersion t = new TariffVersion();
        t.setVersionNo(no);
        t.setLegalBasis(legalBasis.trim());
        t.setEffectiveFrom(from);
        t.setStatus(ApprovalStatus.PENDING_APPROVAL);
        t.setCreatedBy(user);
        rates.forEach(r -> t.addRate(new RateLine(r.rateClass().trim(), r.unitRate())));
        return t;
    }

    private void requireDifferentUser(String maker, String checker) {
        if (Objects.equals(maker, checker))
            throw new BusinessRuleException("Maker-checker: you cannot approve an entry you created");
    }

    SubSource findSub(String code) {
        return subSources.findByCode(code).orElseThrow(() -> new NotFoundException("Sub-source " + code + " not found"));
    }

    private LocalDate today() { return LocalDate.now(clock); }
}
