package com.stanislavsharov.dpp.passportversion.application;

import com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator;
import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.passportversion.domain.PassportVersion;
import com.stanislavsharov.dpp.passportversion.persistence.PassportVersionRepository;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import java.util.*;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class PassportVersionService {
    private final PassportVersionRepository repository;
    private final PassportRepository passports;
    private final PassportSchemaVersionRepository schemaVersions;
    private final JsonSchemaValidator jsonSchemaValidator;

    public PassportVersionService(PassportVersionRepository repository, PassportRepository passports,
                                  PassportSchemaVersionRepository schemaVersions,
                                  JsonSchemaValidator jsonSchemaValidator) {
        this.repository = repository;
        this.passports = passports;
        this.schemaVersions = schemaVersions;
        this.jsonSchemaValidator = jsonSchemaValidator;

    }

    @PreAuthorize("@passportVersionAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public PassportVersion create(UUID organizationId, UUID passportId, UUID schemaVersionId, Map<String, Object> data) {
        requireId(organizationId, "organizationId");
        requireId(passportId, "passportId");
        requireId(schemaVersionId, "schemaVersionId");
        if (data == null) {
            throw new InvalidParameterException("data cannot be null");
        }
        Passport passport = passports.findByOrganizationIdAndIdForUpdate(organizationId, passportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));
        var schemaVersion = schemaVersions.findById(schemaVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));

        if (!passport.getProduct().getCategory().getId().equals(schemaVersion.getSchema().getCategory().getId())) {
            throw new InvalidParameterException("Schema category must match product category");
        }

        int latest = repository.findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(
                organizationId, passportId).map(PassportVersion::getVersionNumber).orElse(0);
        if (latest == Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum version number reached");
        }
        PassportVersion snapshot;
        try {
            snapshot = new PassportVersion(passport, schemaVersion, latest + 1, data);
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException(exception.getMessage());
        }
        return repository.saveAndFlush(snapshot);
    }

    @PreAuthorize("@passportVersionAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public PassportVersion validateVersion(UUID organizationId, UUID passportId, UUID schemaVersionId, Map<String, Object> data) {
        requireId(organizationId, "organizationId");
        requireId(passportId, "passportId");
        requireId(schemaVersionId, "schemaVersionId");
        if (data == null) {
            throw new InvalidParameterException("data cannot be null");
        }
        Passport passport = passports.findByOrganizationIdAndIdForUpdate(organizationId, passportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));
        var schemaVersion = schemaVersions.findById(schemaVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));

        if (!passport.getProduct().getCategory().getId().equals(schemaVersion.getSchema().getCategory().getId())) {
            throw new InvalidParameterException("Schema category must match product category");
        }

        var result = jsonSchemaValidator.validateData(schemaVersion.getDefinition(), data);

        if (!result.valid()){
            throw new InvalidParameterException(
                    "Data does not match schema: " + result.errors());
        }

        int latest = repository.findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(
                organizationId, passportId).map(PassportVersion::getVersionNumber).orElse(0);
        if (latest == Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum version number reached");
        }
        PassportVersion snapshot;
        try {
            snapshot = new PassportVersion(passport, schemaVersion, latest + 1, data);
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException(exception.getMessage());
        }
        return repository.saveAndFlush(snapshot);
    }


    @PreAuthorize("@passportVersionAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public PassportVersion findById(UUID organizationId, UUID id) {
        return findRequired(organizationId, id);
    }

    @PreAuthorize("@passportVersionAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<PassportVersion> findAll(UUID organizationId, UUID passportId) {
        requirePassport(organizationId, passportId);
        return repository.findAllByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(organizationId, passportId);
    }

    @PreAuthorize("@passportVersionAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public PassportVersion findLatest(UUID organizationId, UUID passportId) {
        requirePassport(organizationId, passportId);
        return repository.findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(organizationId, passportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport version not found"));
    }

    @PreAuthorize("@passportVersionAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public PassportVersion findByVersionNumber(UUID organizationId, UUID passportId, int versionNumber) {
        requirePassport(organizationId, passportId);
        if (versionNumber <= 0) {
            throw new InvalidParameterException("versionNumber must be positive");
        }
        return repository.findByPassport_Product_Organization_IdAndPassport_IdAndVersionNumber(organizationId, passportId, versionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport version not found"));
    }

    private PassportVersion findRequired(UUID organizationId, UUID id) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        return repository.findByPassport_Product_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport version not found"));
    }

    private void requirePassport(UUID organizationId, UUID passportId) {
        requireId(organizationId, "organizationId");
        requireId(passportId, "passportId");
        if (passports.findByProduct_Organization_IdAndId(organizationId, passportId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found");
        }
    }
}
