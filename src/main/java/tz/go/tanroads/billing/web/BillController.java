package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.BillStatus;
import tz.go.tanroads.billing.service.BillingService;
import tz.go.tanroads.billing.service.BusinessRuleException;
import tz.go.tanroads.billing.service.PaymentService;

@RestController
@RequestMapping("/api/bills")
public class BillController {
    private final BillingService billing;
    private final PaymentService payments;
    private final boolean simulationEnabled;

    public BillController(BillingService billing, PaymentService payments,
                          @Value("${app.gepg.simulation-enabled:false}") boolean simulationEnabled) {
        this.billing = billing; this.payments = payments; this.simulationEnabled = simulationEnabled;
    }

    @GetMapping
    List<BillSummaryDto> list(@RequestParam(required = false) BillStatus status) { return billing.list(status); }

    @GetMapping("/{billNo}")
    BillDto get(@PathVariable String billNo) { return billing.get(billNo); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MAKER')")
    BillDto create(@Valid @RequestBody BillRequest req, Principal p) { return billing.createBill(req, p.getName()); }

    @PostMapping("/{billNo}/reminders")
    BillDto remind(@PathVariable String billNo, Principal p) { return billing.sendReminder(billNo, p.getName()); }

    @PostMapping("/{billNo}/late-penalty")
    @PreAuthorize("hasRole('MAKER')")
    BillDto penalty(@PathVariable String billNo, Principal p) { return billing.applyLatePenalty(billNo, p.getName()); }

    @PostMapping("/{billNo}/cancel")
    @PreAuthorize("hasRole('CHECKER')")
    BillDto cancel(@PathVariable String billNo, @Valid @RequestBody CancelRequest req, Principal p) {
        return billing.cancel(billNo, req.reason(), p.getName());
    }

    /** Development only: pretend the payer paid through GePG. Disabled when app.gepg.simulation-enabled=false. */
    @PostMapping("/{billNo}/simulate-payment")
    PaymentDto simulate(@PathVariable String billNo, @Valid @RequestBody(required = false) SimulatePaymentRequest req,
                        Principal p) {
        if (!simulationEnabled) throw new BusinessRuleException("Payment simulation is switched off");
        return payments.simulate(billNo, req == null ? null : req.amount(), req == null ? null : req.channel(), p.getName());
    }
}
