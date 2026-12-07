package tz.go.tanroads.billing.web;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.PaymentDto;
import tz.go.tanroads.billing.service.PaymentService;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;

    public PaymentController(PaymentService payments) { this.payments = payments; }

    @GetMapping
    List<PaymentDto> list() { return payments.list(); }

    @PostMapping("/reconcile")
    @PreAuthorize("hasRole('CHECKER')")
    Map<String, Integer> reconcile(Principal p) { return Map.of("reconciled", payments.reconcileAll(p.getName())); }
}
