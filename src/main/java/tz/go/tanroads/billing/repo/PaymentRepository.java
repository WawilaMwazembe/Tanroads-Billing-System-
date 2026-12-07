package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.Payment;
import tz.go.tanroads.billing.domain.ReconStatus;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByReceiptNo(String receiptNo);
    List<Payment> findAllByOrderByPaidOnDescIdDesc();
    List<Payment> findByReconStatus(ReconStatus status);
}
