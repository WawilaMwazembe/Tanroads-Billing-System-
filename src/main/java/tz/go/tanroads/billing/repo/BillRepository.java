package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.Bill;
import tz.go.tanroads.billing.domain.SourceSystem;

public interface BillRepository extends JpaRepository<Bill, Long> {
    Optional<Bill> findByBillNo(String billNo);
    Optional<Bill> findByControlNumber(String controlNumber);
    List<Bill> findAllByOrderByBillDateDescIdDesc();
    Optional<Bill> findBySourceSystemAndExternalRef(SourceSystem sourceSystem, String externalRef);
}
