package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private LocalDateTime loggedAt = LocalDateTime.now();
    private String username;
    private String action;
    private String entity;
    private String entityKey;
    private String detail;

    public AuditLog() { }
    public AuditLog(String username, String action, String entity, String entityKey, String detail) {
        this.username = username; this.action = action; this.entity = entity;
        this.entityKey = entityKey;
        this.detail = detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail;
    }

    public Long getId() { return id; }
    public LocalDateTime getLoggedAt() { return loggedAt; }
    public String getUsername() { return username; }
    public String getAction() { return action; }
    public String getEntity() { return entity; }
    public String getEntityKey() { return entityKey; }
    public String getDetail() { return detail; }
}
