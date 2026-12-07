package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.ApiError;
import tz.go.tanroads.billing.api.GepgPaymentNotice;
import tz.go.tanroads.billing.service.PaymentService;

/**
 * Receives payment notifications from GePG. Prototype: JSON plus a shared token header.
 * Production: GePG posts signed XML; verify GePG's signature with its public certificate before trusting it.
 */
@RestController
public class GepgCallbackController {
    private final PaymentService payments;
    private final byte[] token;

    public GepgCallbackController(PaymentService payments, @Value("${app.gepg.callback-token}") String token) {
        this.payments = payments;
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/api/gepg/callback")
    ResponseEntity<?> callback(@RequestHeader(value = "X-GePG-Token", required = false) String header,
                               @Valid @RequestBody GepgPaymentNotice notice) {
        if (header == null || !MessageDigest.isEqual(token, header.getBytes(StandardCharsets.UTF_8)))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError("Invalid GePG token", null));
        return ResponseEntity.ok(payments.recordGepgPayment(notice, "gepg"));
    }
}
