package tz.go.tanroads.billing.api;

import java.util.List;

public record SourceDto(String code, String name, List<SubSourceDto> subSources) { }
