package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** An external system (e.g. the weighbridge) allowed to send charges to the billing hub. */
@Entity
@Table(name = "source_system")
public class SourceSystem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String code;
    private String name;
    private String apiKeyHash;
    private String webhookSecret;
    private String callbackUrl;
    private String allowedSubSources;   // comma-separated sub-source codes, e.g. "AL-01,AL-02"
    private boolean active = true;
    private String createdBy;
    private LocalDateTime createdAt = LocalDateTime.now();

    public List<String> allowedList() {
        return Arrays.stream(allowedSubSources.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public boolean allows(String subSourceCode) { return allowedList().contains(subSourceCode); }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getApiKeyHash() { return apiKeyHash; }
    public void setApiKeyHash(String apiKeyHash) { this.apiKeyHash = apiKeyHash; }
    public String getWebhookSecret() { return webhookSecret; }
    public void setWebhookSecret(String webhookSecret) { this.webhookSecret = webhookSecret; }
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    public String getAllowedSubSources() { return allowedSubSources; }
    public void setAllowedSubSources(String allowedSubSources) { this.allowedSubSources = allowedSubSources; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
