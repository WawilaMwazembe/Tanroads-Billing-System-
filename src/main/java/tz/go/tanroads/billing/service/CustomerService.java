package tz.go.tanroads.billing.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.api.CustomerDto;
import tz.go.tanroads.billing.api.NewCustomerRequest;
import tz.go.tanroads.billing.domain.Customer;
import tz.go.tanroads.billing.repo.CustomerRepository;

@Service
public class CustomerService {
    private final CustomerRepository customers;
    private final AuditService audit;

    public CustomerService(CustomerRepository customers, AuditService audit) {
        this.customers = customers; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<CustomerDto> list() { return customers.findAllByOrderByNameAsc().stream().map(Mapper::customer).toList(); }

    @Transactional
    public CustomerDto create(NewCustomerRequest r, String user) {
        String tin = r.tin().trim();
        if (customers.findByTin(tin).isPresent()) throw new BusinessRuleException("A customer with TIN " + tin + " exists");
        Customer c = customers.save(new Customer(tin, r.name().trim(), r.customerType(), r.region(), r.phone(), r.email()));
        audit.log(user, "CUSTOMER_CREATED", "Customer", tin, c.getName());
        return Mapper.customer(c);
    }
}
