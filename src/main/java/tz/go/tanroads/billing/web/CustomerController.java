package tz.go.tanroads.billing.web;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tz.go.tanroads.billing.api.CustomerDto;
import tz.go.tanroads.billing.api.NewCustomerRequest;
import tz.go.tanroads.billing.service.CustomerService;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final CustomerService customers;

    public CustomerController(CustomerService customers) { this.customers = customers; }

    @GetMapping
    List<CustomerDto> list() { return customers.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MAKER')")
    CustomerDto create(@Valid @RequestBody NewCustomerRequest req, Principal p) { return customers.create(req, p.getName()); }
}
