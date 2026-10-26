package com.stanislavsharov.dpp.product_category.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductCategoryService {

    private final OrganizationRepository organizationRepository;
    private final ProductCategoryRepository productCategoryRepository;


    public ProductCategoryService(OrganizationRepository organizationRepository, ProductCategoryRepository productCategoryRepository){
        this.organizationRepository = organizationRepository;
        this.productCategoryRepository = productCategoryRepository;
    }

    public ProductCategory createCategory(String code, String name, Authentication authentication, UUID organizationId ) {
        requireId(organizationId, "organizationId");
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new InvalidParameterException("name must contain between 1 and 255 characters");
        }
        if (code == null || code.isBlank() || code.length() > 255) {
            throw new InvalidParameterException("code must contain between 1 and 255 characters");
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));

        return productCategoryRepository.save(new ProductCategory(code, name));

    }

    public List<ProductCategory> findAll(String code, UUID organizationId) {
//        throw new UnsupportedOperationException("Not implemented yet");
        requireId(organizationId, "organizationId");
        if (code == null || code.isBlank() || code.length() > 255) {
            throw new InvalidParameterException("code must contain between 1 and 255 characters");
        }

        return productCategoryRepository.findAllByOrganizationIdAndCode(organizationId,code);
    }

    public ProductCategory getCategoryById(UUID categoryId) {

        requireId(categoryId, "categoryId");
        return productCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
//        throw new UnsupportedOperationException("Not implemented yet");
    }

    public ProductCategory updateCategory(UUID categoryId, UUID organizationId,  String code, String name, boolean active) {
       requireId(categoryId, "categoryId");
        if (code == null || code.isBlank() || code.length() > 255) {
            throw new InvalidParameterException("code must contain between 1 and 255 characters");
        }
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new InvalidParameterException("name must contain between 1 and 255 characters");
        }

        ProductCategory productCategory = productCategoryRepository.findByOrganizationIdAndCategotyId(organizationId, categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));


        productCategory.updateDetails(name, code);
        productCategoryRepository.flush();

        return productCategory;
        //throw new UnsupportedOperationException("Not implemented yet");
    }

    public void deleteCategory(UUID categoryId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
