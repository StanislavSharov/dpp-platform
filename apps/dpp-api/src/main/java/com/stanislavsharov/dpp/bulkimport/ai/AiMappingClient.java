package com.stanislavsharov.dpp.bulkimport.ai;

import com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingResponse;

import java.util.List;
import java.util.Map;

public interface AiMappingClient {

    AiMappingResponse suggest(Map<String, List<String>> columns, List<String> availableFields);
}