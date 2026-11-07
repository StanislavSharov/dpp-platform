package com.stanislavsharov.dpp.bulkimport.ai;

import com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingResponse;

import java.util.List;
import java.util.Map;

public class OpenAiMappingClient implements AiMappingClient {

    @Override
    public AiMappingResponse suggest(List<String> csvHeaders, List<String> availableFields, List<Map<String, String>> sampleRows) {
        return null;
    }



}
