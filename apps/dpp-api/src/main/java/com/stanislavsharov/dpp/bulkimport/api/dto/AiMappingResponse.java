package com.stanislavsharov.dpp.bulkimport.api.dto;

import java.util.List;

public record AiMappingResponse(
        List<AiMappingSuggestion> suggestions,
        List<String> unmappedHeaders
) {
    public AiMappingResponse {
        suggestions = List.copyOf(suggestions);
        unmappedHeaders = List.copyOf(unmappedHeaders);
    }
}
