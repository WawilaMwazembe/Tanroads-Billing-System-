package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.RevenueSource;

public interface RevenueSourceRepository extends JpaRepository<RevenueSource, Long> {
    Optional<RevenueSource> findByCode(String code);
    List<RevenueSource> findAllByOrderByIdAsc();
}
