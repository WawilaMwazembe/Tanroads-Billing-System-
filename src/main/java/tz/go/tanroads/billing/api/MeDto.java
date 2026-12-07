package tz.go.tanroads.billing.api;

import java.util.List;

public record MeDto(String username, String displayName, List<String> roles) { }
