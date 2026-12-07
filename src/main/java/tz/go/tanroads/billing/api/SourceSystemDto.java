package tz.go.tanroads.billing.api;

import java.time.LocalDateTime;
import java.util.List;

public record SourceSystemDto(String code, String name, String callbackUrl, List<String> allowedSubSources,
                              boolean active, String createdBy, LocalDateTime createdAt,
                              long pendingEvents, long failedEvents) { }
