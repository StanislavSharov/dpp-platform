package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.ai.AiMappingClient;
import com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingResponse;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class AiMappingService {
    private final AiMappingClient client;
    private final PassportSchemaVersionRepository schemaVersions;
    private final TransactionTemplate readTransaction;

    public AiMappingService(AiMappingClient client, PassportSchemaVersionRepository schemaVersions,
                            PlatformTransactionManager transactionManager) {
        this.client = client;
        this.schemaVersions = schemaVersions;
        this.readTransaction = new TransactionTemplate(transactionManager);
        this.readTransaction.setReadOnly(true);
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    public AiMappingResponse suggestMapping(UUID organizationId, UUID categoryId, UUID schemaVersionId,
                                           Map<String, List<String>> columns) {
        requireId(organizationId, "organizationId");
        requireId(categoryId, "categoryId");
        requireId(schemaVersionId, "schemaVersionId");
        // Resolve lazy relationships inside the transaction, then release the DB connection before HTTP.
        List<String> fields = readTransaction.execute(status -> {
            var version = schemaVersions.findById(schemaVersionId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
            if (!version.getSchema().getCategory().getId().equals(categoryId)) {
                throw new InvalidParameterException("Schema version does not belong to the selected category");
            }
            var available = new ArrayList<>(List.of("product.identifier", "product.name"));
            // Only explicitly declared top-level properties are mapping targets.
            if (version.getDefinition().get("properties") instanceof Map<?, ?> properties) {
                properties.keySet().stream().map(String.class::cast).sorted()
                        .map(name -> "passport." + name).forEach(available::add);
            }
            return List.copyOf(available);
        });
        return client.suggest(columns, fields);
    }
}
