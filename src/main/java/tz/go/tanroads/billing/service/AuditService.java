package tz.go.tanroads.billing.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tz.go.tanroads.billing.domain.AuditLog;
import tz.go.tanroads.billing.repo.AuditLogRepository;

@Service
public class AuditService {
    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(String user, String action, String entity, String key, String detail) {
        repo.save(new AuditLog(user, action, entity, key, detail));
    }
}
