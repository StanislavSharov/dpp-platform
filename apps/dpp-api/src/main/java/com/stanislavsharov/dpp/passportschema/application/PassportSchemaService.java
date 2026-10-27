package com.stanislavsharov.dpp.passportschema.application;

import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschema.persistence.PassportSchemaRepository;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import java.util.*;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class PassportSchemaService {
    private final PassportSchemaRepository repository;
    private final ProductCategoryRepository categories;
    private final PassportSchemaVersionRepository versions;

    public PassportSchemaService(PassportSchemaRepository repository, ProductCategoryRepository categories,
                                 PassportSchemaVersionRepository versions) {
        this.repository = repository;
        this.categories = categories;
        this.versions = versions;
    }

    @PreAuthorize("@passportSchemaAuth.canCreate(authentication)")
    @Transactional
    public PassportSchema create(UUID categoryId, String code, String name) {
        requireId(categoryId, "categoryId");
        if (code == null || code.isBlank() || code.length() > 50) {
            throw new InvalidParameterException("code must contain between 1 and 50 characters");
        }
        validateName(name);
        var category = categories.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        if (repository.existsByCategory_IdAndCode(categoryId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Schema code already exists for this category");
        }
        return repository.saveAndFlush(new PassportSchema(category, code, name));
    }

    @PreAuthorize("@passportSchemaAuth.canRead(authentication)")
    @Transactional(readOnly = true)
    public PassportSchema findById(UUID id) {
        return findRequired(id);
    }

    @PreAuthorize("@passportSchemaAuth.canRead(authentication)")
    @Transactional(readOnly = true)
    public List<PassportSchema> findAll() {
        return repository.findAll();
    }

    @PreAuthorize("@passportSchemaAuth.canRead(authentication)")
    @Transactional(readOnly = true)
    public List<PassportSchema> findAllByCategoryId(UUID categoryId) {
        requireId(categoryId, "categoryId");
        if (!categories.existsById(categoryId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found");
        }
        return repository.findAllByCategory_Id(categoryId);
    }

    @PreAuthorize("@passportSchemaAuth.canUpdate(authentication)")
    @Transactional
    public PassportSchema update(UUID id, String name) {
        validateName(name);
        PassportSchema schema = findRequired(id);
        schema.updateName(name);
        repository.flush();
        return schema;
    }

    @PreAuthorize("@passportSchemaAuth.canDelete(authentication)")
    @Transactional
    public void delete(UUID id) {
        requireId(id, "id");
        PassportSchema schema = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport schema not found"));
        if (versions.existsBySchema_Id(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Schema has versions and cannot be deleted");
        }
        repository.delete(schema);
        repository.flush();
    }

    private PassportSchema findRequired(UUID id) {
        requireId(id, "id");
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport schema not found"));
    }

    private void validateName(String name) {
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new InvalidParameterException("name must contain between 1 and 100 characters");
        }
    }
}
