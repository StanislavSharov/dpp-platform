package com.stanislavsharov.dpp.passportdraft.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.passportdraft.domain.*;
import com.stanislavsharov.dpp.passportdraft.persistence.PassportDraftRepository;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.passport.application.PassportService;
import com.stanislavsharov.dpp.passport.domain.PassportDataInvalidException;
import com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class PassportDraftService {
    private final PassportDraftRepository repository;
    private final PassportRepository passports;
    private final PassportSchemaVersionRepository schemas;
    private final JsonSchemaValidator validator;
    private final PassportService passportService;

    public PassportDraftService(PassportDraftRepository repository, PassportRepository passports,
                                PassportSchemaVersionRepository schemas, JsonSchemaValidator validator,
                                PassportService passportService) {
        this.repository = repository;
        this.passports = passports;
        this.schemas = schemas;
        this.validator = validator;
        this.passportService = passportService;
    }

    @PreAuthorize("@passportDraftAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public PassportDraft create(UUID organizationId, UUID passportId, UUID schemaVersionId,
                                String title, Map<String, Object> data) {
        requireId(schemaVersionId, "schemaVersionId");
        validatePayload(title, data);
        Passport passport = lockPassport(organizationId, passportId);
        return createForPassport(passport, schemaVersionId, title, data);
    }

    @PreAuthorize("@passportDraftAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public PassportDraft createForProduct(UUID organizationId, UUID productId, UUID schemaVersionId,
                                         String title, Map<String, Object> data) {
        requireId(schemaVersionId, "schemaVersionId");
        validatePayload(title, data);
        Passport passport = passportService.getOrCreate(organizationId, productId);
        return createForPassport(lockPassport(organizationId, passport.getId()), schemaVersionId, title, data);
    }

    private PassportDraft createForPassport(Passport passport, UUID schemaVersionId, String title, Map<String, Object> data) {
        UUID passportId = passport.getId();
        if (repository.countByPassport_Id(passportId) >= 10) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A passport can have at most 10 drafts");
        }
        var schema = schemas.findById(schemaVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
        if (!passport.getProduct().getCategory().getId().equals(schema.getSchema().getCategory().getId())) {
            throw new InvalidParameterException("Schema category must match product category");
        }
        try {
            return repository.saveAndFlush(new PassportDraft(passport, schema, title, data));
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException(exception.getMessage());
        }
    }

    @PreAuthorize("@passportDraftAuth.canUpdate(#organizationId, authentication)")
    @Transactional
    public PassportDraft update(UUID organizationId, UUID passportId, UUID draftId, long expectedVersion,
                                String title, Map<String, Object> data) {
        validatePayload(title, data);
        requireId(draftId, "draftId");
        Passport passport = lockPassport(organizationId, passportId);
        PassportDraft draft = lockDraft(organizationId, passportId, draftId);
        checkVersion(draft, expectedVersion);
        try {
            draft.rename(title);
            draft.replaceData(data);
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException(exception.getMessage());
        }
        repository.flush();
        refreshStatus(passport);
        passports.flush();
        return draft;
    }

    @PreAuthorize("@passportDraftAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public PassportDraft findById(UUID organizationId, UUID passportId, UUID draftId) {
        return findRequired(organizationId, passportId, draftId);
    }

    @PreAuthorize("@passportDraftAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<PassportDraft> findAll(UUID organizationId, UUID passportId) {
        validateParentIds(organizationId, passportId);
        if (passports.findByProduct_Organization_IdAndId(organizationId, passportId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found");
        }
        return repository.findAllByPassport_Product_Organization_IdAndPassport_IdOrderByUpdatedAtDesc(organizationId, passportId);
    }

    @PreAuthorize("@passportDraftAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void delete(UUID organizationId, UUID passportId, UUID draftId) {
        requireId(draftId, "draftId");
        Passport passport = lockPassport(organizationId, passportId);
        PassportDraft draft = lockDraft(organizationId, passportId, draftId);
        repository.delete(draft);
        repository.flush();
        refreshStatus(passport);
        passports.flush();
    }

    @PreAuthorize("@passportDraftAuth.canValidate(#organizationId, authentication)")
    @Transactional
    public DraftValidationResult validateDraft(UUID organizationId, UUID passportId, UUID draftId, long expectedVersion) {
        requireId(draftId, "draftId");
        Passport passport = lockPassport(organizationId, passportId);
        PassportDraft draft = lockDraft(organizationId, passportId, draftId);
        checkVersion(draft, expectedVersion);
        var result = validator.validateData(draft.getSchemaVersion().getDefinition(), draft.getData());
        if (result.valid()) draft.markValidated();
        else draft.markDraft();
        repository.flush();
        refreshStatus(passport);
        passports.flush();
        return new DraftValidationResult(draft.getId(), result.valid(), result.errors(), draft.getStatus(), draft.getVersion());
    }

    @PreAuthorize("@passportDraftAuth.canPublish(#organizationId, authentication)")
    @Transactional
    public Passport publishDraft(UUID organizationId, UUID passportId, UUID draftId, long expectedVersion) {
        requireId(draftId, "draftId");
        Passport passport = lockPassport(organizationId, passportId);
        PassportDraft draft = lockDraft(organizationId, passportId, draftId);
        checkVersion(draft, expectedVersion);
        if (draft.getStatus() != DraftStatus.VALIDATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only validated drafts can be published");
        }
        if (!passport.getProduct().getCategory().getId().equals(draft.getSchemaVersion().getSchema().getCategory().getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Schema category must match product category");
        }
        var data = draft.getData();
        var result = validator.validateData(draft.getSchemaVersion().getDefinition(), data);
        if (!result.valid()) throw new PassportDataInvalidException(result.errors());
        passport.publish(data, draft.getSchemaVersion());
        repository.delete(draft);
        repository.flush();
        passports.flush();
        return passport;
    }

    private void refreshStatus(Passport passport) {
        passport.refreshDraftStatus(repository.existsByPassport_IdAndStatus(passport.getId(), DraftStatus.VALIDATED));
    }

    private PassportDraft findRequired(UUID organizationId, UUID passportId, UUID draftId) {
        validateParentIds(organizationId, passportId);
        requireId(draftId, "draftId");
        return repository.findByPassport_Product_Organization_IdAndPassport_IdAndId(organizationId, passportId, draftId)
                .orElseThrow(() -> new PassportDraftNotFoundException(draftId));
    }

    private PassportDraft lockDraft(UUID organizationId, UUID passportId, UUID draftId) {
        return repository.findForUpdate(organizationId, passportId, draftId)
                .orElseThrow(() -> new PassportDraftNotFoundException(draftId));
    }

    private Passport lockPassport(UUID organizationId, UUID passportId) {
        validateParentIds(organizationId, passportId);
        return passports.findByOrganizationIdAndIdForUpdate(organizationId, passportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));
    }

    private void validateParentIds(UUID organizationId, UUID passportId) {
        requireId(organizationId, "organizationId");
        requireId(passportId, "passportId");
    }

    private void checkVersion(PassportDraft draft, long expectedVersion) {
        if (expectedVersion < 0) throw new InvalidParameterException("expectedVersion cannot be negative");
        if (draft.getVersion() != expectedVersion) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft was changed by another request");
        }
    }

    private void validatePayload(String title, Map<String, Object> data) {
        if (title == null || title.trim().isBlank() || title.trim().length() > 120) {
            throw new InvalidParameterException("title must contain between 1 and 120 characters");
        }
        if (data == null) throw new InvalidParameterException("data cannot be null");
    }
}
