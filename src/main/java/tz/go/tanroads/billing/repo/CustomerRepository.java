package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByTin(String tin);
    List<Customer> findAllByOrderByNameAsc();
}
