package tz.go.tanroads.billing.repo;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.EventStatus;
import tz.go.tanroads.billing.domain.IntegrationEvent;
import tz.go.tanroads.billing.domain.SourceSystem;

public interface IntegrationEventRepository extends JpaRepository<IntegrationEvent, Long> {
    List<IntegrationEvent> findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(EventStatus status, LocalDateTime now);
    List<IntegrationEvent> findTop100ByOrderByIdDesc();
    long countBySourceSystemAndStatus(SourceSystem system, EventStatus status);
}
