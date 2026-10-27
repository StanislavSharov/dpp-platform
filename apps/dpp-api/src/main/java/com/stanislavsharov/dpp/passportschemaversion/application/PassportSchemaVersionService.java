package com.stanislavsharov.dpp.passportschemaversion.application;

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

    public PassportSchemaVersionService(PassportSchemaVersionRepository repository, PassportSchemaRepository schemas) {
        this.repository = repository;
        this.schemas = schemas;
    }

    public List<PassportSchemaVersion> findAllBySchema_IdOrderByVersionNumberDesc(UUID schemaId) {
        requireSchema(schemaId);
        return repository.findAllBySchema_IdOrderByVersionNumberDesc(schemaId);
    }

    public PassportSchemaVersion findBySchema_IdAndVersionNumber(UUID schemaId, int versionNumber) {
        requireSchema(schemaId);
        if (versionNumber <= 0) {
            throw new InvalidParameterException("versionNumber must be positive");
        }
        return repository.findBySchema_IdAndVersionNumber(schemaId, versionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
    }

    public boolean existsBySchema_Id(UUID schemaId) {
        requireSchema(schemaId);
        return repository.existsBySchema_Id(schemaId);
    }

    public int findMaxVersionNumber(UUID schemaId) {
        requireSchema(schemaId);
        return repository.findMaxVersionNumber(schemaId);
    }

    private void requireSchema(UUID schemaId) {
        requireId(schemaId, "schemaId");
        if (!schemas.existsById(schemaId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport schema not found");
        }
    }
}
