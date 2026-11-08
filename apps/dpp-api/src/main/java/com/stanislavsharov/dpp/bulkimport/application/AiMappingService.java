package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.ai.AiMappingClient;
import com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class AiMappingService {
    private final AiMappingClient client;

    public AiMappingService(AiMappingClient client) {
        this.client = client;
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    public AiMappingResponse suggestMapping(UUID organizationId, Map<String, List<String>> columns) {
        requireId(organizationId, "organizationId");
        return client.suggest(columns, List.of("product.identifier", "product.name"));
    }
}
