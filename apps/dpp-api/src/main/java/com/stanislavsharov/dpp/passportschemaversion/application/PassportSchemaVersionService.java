package com.stanislavsharov.dpp.passportschemaversion.application;

import com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.passportschema.persistence.PassportSchemaRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import java.util.*;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
@PreAuthorize("@passportSchemaVersionAuth.canRead(authentication)")
@Transactional(readOnly = true)
public class PassportSchemaVersionService {
    private final PassportSchemaVersionRepository repository;
    private final PassportSchemaRepository schemas;
    private final JsonSchemaValidator jsonSchemaValidator;


    public PassportSchemaVersionService(PassportSchemaVersionRepository repository,
                                        PassportSchemaRepository schemas,
                                        JsonSchemaValidator jsonSchemaValidator) {
        this.repository = repository;
        this.schemas = schemas;
        this.jsonSchemaValidator = jsonSchemaValidator;
    }

    @PreAuthorize("@passportSchemaVersionAuth.canCreate(authentication)")
    @Transactional
    public PassportSchemaVersion create(UUID schemaId, Map<String, Object> definition) {
        requireId(schemaId, "schemaId");
        if (definition == null) {
            throw new InvalidParameterException("definition cannot be null");
        }

        jsonSchemaValidator.validateDefinition(definition);

        PassportSchema schema = schemas.findByIdForUpdate(schemaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport schema not found"));
        int latest = repository.findMaxVersionNumber(schemaId);
        if (latest == Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum version number reached");
        }
        PassportSchemaVersion version;
        try {
            version = new PassportSchemaVersion(schema, latest + 1, definition);
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException(exception.getMessage());
        }
        return repository.saveAndFlush(version);
    }

    public PassportSchemaVersion findById(UUID id) {
        return findRequired(id);
    }

    public List<PassportSchemaVersion> findAll(UUID schemaId) {
        requireSchema(schemaId);
        return repository.findAllBySchema_IdOrderByVersionNumberDesc(schemaId);
    }

    public PassportSchemaVersion findByVersionNumber(UUID schemaId, int versionNumber) {
        requireSchema(schemaId);
        if (versionNumber <= 0) {
            throw new InvalidParameterException("versionNumber must be positive");
        }
        return repository.findBySchema_IdAndVersionNumber(schemaId, versionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
    }

    public PassportSchemaVersion findLatest(UUID schemaId) {
        requireSchema(schemaId);
        return repository.findFirstBySchema_IdOrderByVersionNumberDesc(schemaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
    }

    private PassportSchemaVersion findRequired(UUID id) {
        requireId(id, "id");
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
    }

    private void requireSchema(UUID schemaId) {
        requireId(schemaId, "schemaId");
        if (!schemas.existsById(schemaId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport schema not found");
        }
    }
}
