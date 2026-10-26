package com.stanislavsharov.dpp.product.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductService {
    private final ProductCategoryRepository productCategoryRepository;
    private final OrganizationRepository organizationRepository;
    private final ProductRepository productRepository;

    public ProductService(OrganizationRepository organizationRepository,
                          ProductRepository productRepository,
                          ProductCategoryRepository productCategoryRepository) {
        this.organizationRepository = organizationRepository;
        this.productRepository = productRepository;
        this.productCategoryRepository = productCategoryRepository;

    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public Product createProduct(
            Authentication authentication,
            UUID organizationId,
            UUID categoryId,
            String identifier,
            String name,
            String description
    ) {
        requireId(organizationId, "organizationId");
        requireId(categoryId, "categoryId");

        if (identifier == null || identifier.isBlank() || identifier.length() > 100) {
            throw new InvalidParameterException("identifier must contain between 1 and 100 characters");
        }
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new InvalidParameterException("name must contain between 1 and 255 characters");
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        ProductCategory productCategory = productCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product category not found"));
        if (!productCategory.isActive()) {
            throw new InvalidParameterException("Product category must be active");
        }
        if (productRepository.existsByOrganization_IdAndIdentifier(organizationId, identifier)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Product identifier already exists in this organization");
        }

        return productRepository.save(new Product(organization, productCategory, identifier, name, description));

    }

    @PreAuthorize("@productAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<Product> findAll(UUID organizationId, Authentication authentication) {
        requireId(organizationId, "organizationId");

        return productRepository.findAllByOrganization_Id(organizationId);

    }

    @PreAuthorize("@productAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public Product getProductById(
            UUID organizationId,
            UUID productId,
            Authentication authentication
    ) {

        requireId(organizationId, "organizationId");
        requireId(productId, "productId");

        return productRepository.findByOrganization_IdAndId(organizationId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    @PreAuthorize("@productAuth.canUpdate(#organizationId, authentication)")
    @Transactional
    public Product updateProduct(
            UUID organizationId,
            UUID productId,
            String name,
            String description,
            Authentication authentication
    ) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        Product product = productRepository.findByOrganization_IdAndId(organizationId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new InvalidParameterException("name must contain between 1 and 255 characters");
        }
        product.updateDetails(name, description);
        productRepository.flush();
        return product;
    }

    @PreAuthorize("@productAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void deleteProduct(
            UUID organizationId,
            UUID productId,
            Authentication authentication
    ) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");

        Product product = productRepository.findByOrganization_IdAndId(organizationId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        productRepository.delete(product);

    }

}
