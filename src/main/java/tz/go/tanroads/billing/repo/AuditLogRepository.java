package tz.go.tanroads.billing.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tz.go.tanroads.billing.domain.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
