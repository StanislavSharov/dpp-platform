package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.api.dto.BulkImportJobResponse;
import com.stanislavsharov.dpp.bulkimport.api.BulkImportJobMapper;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.ImportFileStorage;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class BulkImportJobService {
    private static final Logger log = LoggerFactory.getLogger(BulkImportJobService.class);
    private final BulkImportJobRepository jobs;
    private final ImportFileStorage storage;
    private final OrganizationRepository organizations;
    private final PassportSchemaVersionRepository schemaVersions;
    private final BulkImportJobMapper mapper;

    public BulkImportJobService(BulkImportJobRepository jobs, ImportFileStorage storage,
                                OrganizationRepository organizations, PassportSchemaVersionRepository schemaVersions,
                                BulkImportJobMapper mapper) {
        this.jobs = jobs;
        this.storage = storage;
        this.organizations = organizations;
        this.schemaVersions = schemaVersions;
        this.mapper = mapper;
    }

    @PreAuthorize("@productAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public BulkImportJobResponse findById(UUID organizationId, UUID jobId) {
        requireId(organizationId, "organizationId");
        requireId(jobId, "jobId");
        var job = jobs.findByOrganization_IdAndId(organizationId, jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import job not found"));
        return mapper.toResponse(job);
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    @Transactional(rollbackFor = IOException.class)
    public BulkImportJobResponse submit(UUID organizationId, UUID categoryId, UUID schemaVersionId,
                                Map<String, String> mapping, InputStream input) throws IOException {
        requireId(organizationId, "organizationId");
        requireId(categoryId, "categoryId");
        requireId(schemaVersionId, "schemaVersionId");
        if (input == null) throw new InvalidParameterException("CSV input cannot be null");
        if (mapping == null || mapping.isEmpty()) {
            throw new InvalidParameterException("Mapping cannot be empty");
        }
        var organization = organizations.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        var schemaVersion = schemaVersions.findById(schemaVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
        if (!schemaVersion.getSchema().getCategory().getId().equals(categoryId)) {
            throw new InvalidParameterException("Schema version does not belong to the selected category");
        }
        Object declaredProperties = schemaVersion.getDefinition().get("properties");
        Map<?, ?> properties = declaredProperties instanceof Map<?, ?> map ? map : Map.of();
        Set<String> targets = new HashSet<>();
        for (var entry : mapping.entrySet()) {
            String column = entry.getKey();
            String target = entry.getValue();
            if (column == null || column.isBlank() || target == null) {
                throw new InvalidParameterException("Mapping columns and targets cannot be blank or null");
            }
            if (!Set.of("product.identifier", "product.name").contains(target)) {
                if (!target.startsWith("passport.") || !properties.containsKey(target.substring("passport.".length()))) {
                    throw new InvalidParameterException("Unsupported mapping target: " + target);
                }
                Object definition = properties.get(target.substring("passport.".length()));
                Object type = definition instanceof Map<?, ?> property ? property.get("type") : null;
                if (!(type instanceof String text) || !Set.of("string", "number", "integer", "boolean").contains(text)) {
                    throw new InvalidParameterException("Unsupported or missing CSV mapping type for " + target);
                }
            }
            if (!targets.add(target)) {
                throw new InvalidParameterException("Multiple columns mapped to " + target);
            }
        }
        if (!targets.containsAll(Set.of("product.identifier", "product.name"))) {
            throw new InvalidParameterException("Mapping must include product.identifier and product.name");
        }
        UUID createdBy = UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
        Map<String, String> confirmedMapping = Map.copyOf(mapping);
        String fileReference = storage.save(input);
        boolean cleanupRegistered = false;
        try {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        try {
                            storage.delete(fileReference);
                        } catch (IOException | RuntimeException exception) {
                            log.error("Failed to remove import file after transaction rollback: {}", fileReference, exception);
                        }
                    }
                }
            });
            cleanupRegistered = true;
            var job = jobs.saveAndFlush(new BulkImportJob(organization, createdBy, categoryId,
                    schemaVersionId, confirmedMapping, fileReference));
            return mapper.toResponse(job);
        } catch (RuntimeException exception) {
            if (!cleanupRegistered) {
                try {
                    storage.delete(fileReference);
                } catch (IOException | RuntimeException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
    }
}
