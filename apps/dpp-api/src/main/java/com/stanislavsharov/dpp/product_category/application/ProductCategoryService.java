package com.stanislavsharov.dpp.product_category.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductCategoryService {
    private final ProductCategoryRepository repository;

    public ProductCategoryService(ProductCategoryRepository repository) {
        this.repository = repository;
    }

    @PreAuthorize("@productCategoryAuth.canCreate(authentication)")
    @Transactional
    public ProductCategory createCategory(String code, String name) {
        validateDetails(code, name);
        if (repository.findByCode(code).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category code already exists");
        }
        try {
            return repository.saveAndFlush(new ProductCategory(code, name));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category conflicts with existing data", exception);
        }
    }

    @PreAuthorize("@productCategoryAuth.canFindAll(authentication)")
    @Transactional(readOnly = true)
    public List<ProductCategory> findAll() {
        return repository.findAll();
    }

    @PreAuthorize("@productCategoryAuth.canFindById(#categoryId, authentication)")
    @Transactional(readOnly = true)
    public ProductCategory getCategoryById(UUID categoryId) {
        return findRequiredCategory(categoryId);
    }

    @PreAuthorize("@productCategoryAuth.canUpdate(#categoryId, authentication)")
    @Transactional
    public ProductCategory updateCategory(UUID categoryId, String code, String name, boolean active) {
        requireId(categoryId, "categoryId");
        validateDetails(code, name);
        ProductCategory category = findRequiredCategory(categoryId);
        repository.findByCode(code)
                .filter(existing -> !categoryId.equals(existing.getId()))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Category code already exists");
                });
        category.updateDetails(name, code, active);
        try {
            repository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category conflicts with existing data", exception);
        }
        return category;
    }

    @PreAuthorize("@productCategoryAuth.canDelete(#categoryId, authentication)")
    @Transactional
    public void deleteCategory(UUID categoryId) {
        ProductCategory category = findRequiredCategory(categoryId);
        if (repository.isUsedByProducts(categoryId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category is used by products");
        }
        try {
            repository.delete(category);
            repository.flush();
        } catch (DataIntegrityViolationException exception) {
            // The foreign key also protects against a product being added after the check.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category is referenced by existing data", exception);
        }
    }

    private ProductCategory findRequiredCategory(UUID categoryId) {
        requireId(categoryId, "categoryId");
        return repository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
    }

    private void validateDetails(String code, String name) {
        if (code == null || code.isBlank() || code.length() > 50) {
            throw new InvalidParameterException("code must contain between 1 and 50 characters");
        }
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new InvalidParameterException("name must contain between 1 and 100 characters");
        }
    }
}
