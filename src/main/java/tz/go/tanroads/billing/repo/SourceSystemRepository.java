package tz.go.tanroads.billing.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.SourceSystem;

public interface SourceSystemRepository extends JpaRepository<SourceSystem, Long> {
    Optional<SourceSystem> findByCode(String code);
    Optional<SourceSystem> findByApiKeyHash(String apiKeyHash);
    List<SourceSystem> findAllByOrderByCodeAsc();
}
