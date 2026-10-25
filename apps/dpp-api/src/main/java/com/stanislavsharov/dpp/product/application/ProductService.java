package com.stanislavsharov.dpp.product.application;


import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductService {
    private final ProductCategoryRepository productCategoryRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final ProductRepository productRepository;

    public ProductService(OrganizationRepository organizationRepository,
                          MembershipRepository membershipRepository,
                          ProductRepository productRepository,
                          ProductCategoryRepository productCategoryRepository) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.productRepository = productRepository;
        this.productCategoryRepository = productCategoryRepository;

    }


        @Transactional
        public Product createProduct(
                Authentication authentication,
                UUID organizationId,
                UUID categoryId,
                String identifier,
                String name,
                String description
        ){
            if (authentication == null || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
                throw new InvalidCredentialsException();
            }
            UUID userId;
            try {
                userId = UUID.fromString(authentication.getName());
            } catch (IllegalArgumentException exception) {
                throw new InvalidCredentialsException();
            }

            requireId(userId, "userId");
            requireId(organizationId, "organizationId");
            requireId(categoryId, "categoryId");

            Membership membership = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId)
                    .orElseThrow(() -> new AccessDeniedException("You cannot create products in this organization"));
            MembershipRole role = membership.getRole();
            if (role != MembershipRole.OWNER && role != MembershipRole.ADMIN && role != MembershipRole.EDITOR) {
                throw new AccessDeniedException("You cannot create products in this organization");
            }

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

        @Transactional(readOnly = true)
        public List<Product> findAll(UUID organizationId, Authentication authentication){
        requireId(organizationId, "organizationId");

            if (authentication == null || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
                throw new InvalidCredentialsException();
            }
            UUID userId;
            try {
                userId = UUID.fromString(authentication.getName());
            } catch (IllegalArgumentException exception) {
                throw new InvalidCredentialsException();
            }

            requireId(userId, "userId");


            Membership membership = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId)
                    .orElseThrow(() -> new AccessDeniedException("You cannot read products in this organization"));
            MembershipRole role = membership.getRole();
            if (role != MembershipRole.OWNER && role != MembershipRole.ADMIN && role != MembershipRole.EDITOR) {
                throw new AccessDeniedException("You cannot read products in this organization");
            }

            return productRepository.findAllByOrganization_Id(organizationId);

        }


        @Transactional(readOnly = true)
        public Product getProductById(
                UUID organizationId,
                UUID productId,
                Authentication authentication
        ){

            requireId(organizationId, "organizationId");
            requireId(productId, "productId");

            if (authentication == null || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
                throw new InvalidCredentialsException();
            }
            UUID userId;
            try {
                userId = UUID.fromString(authentication.getName());
            } catch (IllegalArgumentException exception) {
                throw new InvalidCredentialsException();
            }
            requireId(userId, "userId");


            Membership membership = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId)
                    .orElseThrow(() -> new AccessDeniedException("You cannot read products in this organization"));
            MembershipRole role = membership.getRole();
            if (role != MembershipRole.OWNER && role != MembershipRole.ADMIN && role != MembershipRole.EDITOR) {
                throw new AccessDeniedException("You cannot read products in this organization");
            }

            return productRepository.findByOrganization_IdAndId(organizationId, productId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        }

        @Transactional
        public Product updateProduct(
                UUID organizationId,
                UUID productId,
                String name,
                String description,
                Authentication authentication
        ) {
            Product product = getProductById(organizationId, productId, authentication);
            if (name == null || name.isBlank() || name.length() > 255) {
                throw new InvalidParameterException("name must contain between 1 and 255 characters");
            }
            product.updateDetails(name, description);
            productRepository.flush();
            return product;
        }

        @Transactional
        public void deleteProduct(
                UUID organizationId,
                UUID productId,
                Authentication authentication
        ){
            requireId(organizationId, "organizationId");
            requireId(productId, "productId");

            if (authentication == null || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
                throw new InvalidCredentialsException();
            }
            UUID userId;
            try {
                userId = UUID.fromString(authentication.getName());
            } catch (IllegalArgumentException exception) {
                throw new InvalidCredentialsException();
            }
            requireId(userId, "userId");


            Membership membership = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId)
                    .orElseThrow(() -> new AccessDeniedException("You cannot delete products in this organization"));
            MembershipRole role = membership.getRole();
            if (role != MembershipRole.OWNER && role != MembershipRole.ADMIN ) {
                throw new AccessDeniedException("You cannot delete products in this organization");
            }

            Product product = productRepository.findByOrganization_IdAndId(organizationId, productId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
            productRepository.delete(product);


        }

}
