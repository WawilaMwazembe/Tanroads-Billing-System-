package tz.go.tanroads.billing.api;

/** Returned once at registration: the API key and webhook secret are not stored in readable form and cannot be shown again. */
public record SourceSystemCreatedDto(SourceSystemDto system, String apiKey, String webhookSecret) { }
