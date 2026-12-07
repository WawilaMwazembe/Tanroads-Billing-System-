package tz.go.tanroads.billing.api;

import java.util.Map;

public record ApiError(String error, Map<String, String> fields) { }
