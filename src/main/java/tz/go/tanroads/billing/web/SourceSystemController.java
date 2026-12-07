package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.integration.SourceSystemService;

/** Finance manages which external systems may send charges, and watches their notifications. */
@RestController
@RequestMapping("/api/source-systems")
public class SourceSystemController {
    private final SourceSystemService systems;

    public SourceSystemController(SourceSystemService systems) { this.systems = systems; }

    @GetMapping
    List<SourceSystemDto> list() { return systems.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CHECKER')")
    SourceSystemCreatedDto register(@Valid @RequestBody NewSourceSystemRequest req, Principal p) {
        return systems.register(req, p.getName());
    }

    @PostMapping("/{code}/active")
    @PreAuthorize("hasRole('CHECKER')")
    SourceSystemDto setActive(@PathVariable String code, @RequestBody ActiveRequest req, Principal p) {
        return systems.setActive(code, req.active(), p.getName());
    }

    @GetMapping("/events")
    List<IntegrationEventDto> events() { return systems.recentEvents(); }

    @PostMapping("/events/{id}/retry")
    @PreAuthorize("hasRole('CHECKER')")
    IntegrationEventDto retry(@PathVariable Long id, Principal p) { return systems.retry(id, p.getName()); }
}
