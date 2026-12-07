package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.RevenueSource;
import tz.go.tanroads.billing.domain.SubSource;

public interface SubSourceRepository extends JpaRepository<SubSource, Long> {
    Optional<SubSource> findByCode(String code);
    List<SubSource> findBySource(RevenueSource source);
}
