package tz.go.tanroads.billing.integration;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.Bill;
import tz.go.tanroads.billing.domain.Customer;
import tz.go.tanroads.billing.domain.SourceSystem;
import tz.go.tanroads.billing.repo.BillRepository;
import tz.go.tanroads.billing.repo.CustomerRepository;
import tz.go.tanroads.billing.repo.SourceSystemRepository;
import tz.go.tanroads.billing.service.*;

/**
 * Charges arriving from source systems. The hub, not the source system, prices the charge from the
 * catalogue, issues the bill and obtains the GePG control number.
 */
@Service
public class IntegrationService {
    private final SourceSystemRepository systems;
    private final BillRepository bills;
    private final CustomerRepository customers;
    private final BillingService billing;
    private final AuditService audit;
    private final Clock clock;

    public IntegrationService(SourceSystemRepository systems, BillRepository bills, CustomerRepository customers,
                              BillingService billing, AuditService audit, Clock clock) {
        this.systems = systems; this.bills = bills; this.customers = customers;
        this.billing = billing; this.audit = audit; this.clock = clock;
    }

    @Transactional
    public ChargeResponse submit(String systemCode, ChargeRequest req) {
        SourceSystem system = activeSystem(systemCode);
        String ref = req.externalRef().trim();

        var existing = bills.findBySourceSystemAndExternalRef(system, ref);
        if (existing.isPresent()) return response(existing.get(), true);

        for (BillLineRequest line : req.lines())
            if (!system.allows(line.subSourceCode()))
                throw new BusinessRuleException(system.getCode() + " is not allowed to bill " + line.subSourceCode());

        PayerDto p = req.payer();
        Customer customer = customers.findByTin(p.tin().trim()).orElseGet(() -> customers.save(new Customer(
                p.tin().trim(), p.name().trim(), p.customerType() == null ? "Company" : p.customerType(),
                p.region(), p.phone(), p.email())));

        String user = "system:" + system.getCode();
        Bill bill = billing.issue(new BillRequest(customer.getId(), req.chargeDate(),
                req.itemRef() == null ? ref : req.itemRef(), req.lines()), user, system, ref);
        audit.log(user, "CHARGE_RECEIVED", "Bill", bill.getBillNo(), "externalRef " + ref);
        return response(bill, false);
    }

    @Transactional(readOnly = true)
    public ChargeResponse status(String systemCode, String externalRef) {
        SourceSystem system = activeSystem(systemCode);
        Bill bill = bills.findBySourceSystemAndExternalRef(system, externalRef)
                .orElseThrow(() -> new NotFoundException("No charge " + externalRef + " from " + systemCode));
        return response(bill, false);
    }

    private SourceSystem activeSystem(String code) {
        return systems.findByCode(code).filter(SourceSystem::isActive)
                .orElseThrow(() -> new BusinessRuleException("Source system " + code + " is not active"));
    }

    private ChargeResponse response(Bill b, boolean duplicate) {
        return new ChargeResponse(b.getExternalRef(), b.getBillNo(), b.getControlNumber(), b.getTotalAmount(),
                b.paidAmount(), b.balance().max(java.math.BigDecimal.ZERO), b.getDueDate(),
                b.status(LocalDate.now(clock)).name(), duplicate,
                b.getPayments().stream().map(Mapper::payment).toList());
    }
}
