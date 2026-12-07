package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.ChargeRequest;
import tz.go.tanroads.billing.api.ChargeResponse;
import tz.go.tanroads.billing.integration.IntegrationService;

/** API for source systems such as the weighbridge. Authenticated with the X-Api-Key header. */
@RestController
@RequestMapping("/api/integration/v1")
public class IntegrationController {
    private final IntegrationService integration;

    public IntegrationController(IntegrationService integration) { this.integration = integration; }

    /** 201 with a new bill, or 200 with the existing bill when the externalRef was already sent. */
    @PostMapping("/charges")
    ResponseEntity<ChargeResponse> submit(@Valid @RequestBody ChargeRequest req, Principal system) {
        ChargeResponse r = integration.submit(system.getName(), req);
        return ResponseEntity.status(r.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(r);
    }

    /** Current bill, payment and status for a charge: a fallback when a webhook was missed. */
    @GetMapping("/charges/{externalRef}")
    ChargeResponse status(@PathVariable String externalRef, Principal system) {
        return integration.status(system.getName(), externalRef);
    }
}
