package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.service.CatalogueService;

@RestController
@RequestMapping("/api")
public class CatalogueController {
    private final CatalogueService catalogue;

    public CatalogueController(CatalogueService catalogue) { this.catalogue = catalogue; }

    @GetMapping("/sources")
    List<SourceDto> sources() { return catalogue.catalogue(); }

    @GetMapping("/sub-sources/{code}")
    SubSourceDto subSource(@PathVariable String code) { return catalogue.subSource(code); }

    @PostMapping("/sources/{sourceCode}/sub-sources")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MAKER')")
    SubSourceDto createSubSource(@PathVariable String sourceCode, @Valid @RequestBody NewSubSourceRequest req, Principal p) {
        return catalogue.createSubSource(sourceCode, req, p.getName());
    }

    @PostMapping("/sub-sources/{code}/approve")
    @PreAuthorize("hasRole('CHECKER')")
    SubSourceDto approve(@PathVariable String code, Principal p) { return catalogue.approveSubSource(code, p.getName()); }

    @PostMapping("/sub-sources/{code}/status")
    @PreAuthorize("hasRole('CHECKER')")
    SubSourceDto status(@PathVariable String code, @Valid @RequestBody StatusChangeRequest req, Principal p) {
        return catalogue.changeStatus(code, req.status(), p.getName());
    }

    @PostMapping("/sub-sources/{code}/tariffs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MAKER')")
    SubSourceDto addTariff(@PathVariable String code, @Valid @RequestBody NewTariffRequest req, Principal p) {
        return catalogue.addTariffVersion(code, req, p.getName());
    }

    @PostMapping("/sub-sources/{code}/tariffs/{version}/approve")
    @PreAuthorize("hasRole('CHECKER')")
    SubSourceDto approveTariff(@PathVariable String code, @PathVariable int version, Principal p) {
        return catalogue.approveTariff(code, version, p.getName());
    }
}
