package com.stanislavsharov.dpp.product.application;

import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductServiceTest {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final ProductCategoryRepository categories = mock(ProductCategoryRepository.class);
    private final ProductService service = new ProductService(organizations, memberships, products, categories);
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private final Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of());
    private final Organization organization = new Organization("Organization", "organization");
    private final ProductCategory category = new ProductCategory("ELECTRONICS", "Electronics");

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN", "EDITOR"})
    void permittedRolesCreateProductWithoutUserLookups(MembershipRole role) {
        allow(role);
        existingEntities();
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product result = create();

        assertSame(organization, result.getOrganization());
        assertSame(category, result.getCategory());
        assertEquals("SKU-1", result.getIdentifier());
        assertEquals("Laptop", result.getName());
        assertEquals("Description", result.getDescription());
        verify(products).existsByOrganization_IdAndIdentifier(organizationId, "SKU-1");
        verify(products).save(result);
        verifyNoInteractions(users);
    }

    @Test
    void viewerCannotCreateProduct() {
        allow(MembershipRole.VIEWER);
        assertThrows(AccessDeniedException.class, this::create);
        verifyNoInteractions(products, organizations, categories, users);
    }

    @Test
    void nonMemberCannotCreateProduct() {
        assertThrows(AccessDeniedException.class, this::create);
        verify(memberships).findByUser_IdAndOrganization_Id(userId, organizationId);
        verifyNoInteractions(products, organizations, categories, users);
    }

    @Test
    void rejectsMissingAuthenticationAndInvalidIdsBeforeDatabaseAccess() {
        assertThrows(InvalidCredentialsException.class,
                () -> service.createProduct(null, organizationId, categoryId, "SKU-1", "Laptop", null));
        assertThrows(InvalidParameterException.class,
                () -> service.createProduct(authentication, null, categoryId, "SKU-1", "Laptop", null));
        assertThrows(InvalidParameterException.class,
                () -> service.createProduct(authentication, organizationId, null, "SKU-1", "Laptop", null));
        verifyNoInteractions(products, organizations, categories, memberships, users);
    }

    @Test
    void missingOrganizationIsRejected() {
        allow(MembershipRole.OWNER);
        assertThrows(OrganizationNotFoundException.class, this::create);
        verifyNoInteractions(products, categories);
    }

    @Test
    void missingCategoryIsRejected() {
        allow(MembershipRole.OWNER);
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization));
        assertEquals(404, assertThrows(ResponseStatusException.class, this::create).getStatusCode().value());
        verifyNoInteractions(products);
    }

    @Test
    void inactiveCategoryIsRejected() {
        allow(MembershipRole.OWNER);
        existingEntities();
        ReflectionTestUtils.setField(category, "active", false);
        assertThrows(InvalidParameterException.class, this::create);
        verifyNoInteractions(products);
    }

    @Test
    void duplicateIdentifierIsRejectedWithinOrganization() {
        allow(MembershipRole.OWNER);
        existingEntities();
        when(products.existsByOrganization_IdAndIdentifier(organizationId, "SKU-1")).thenReturn(true);
        assertEquals(409, assertThrows(ResponseStatusException.class, this::create).getStatusCode().value());
        verify(products, never()).save(any());
    }

    @Test
    void invalidTextIsRejectedBeforeSaving() {
        allow(MembershipRole.OWNER);
        for (String identifier : new String[]{null, "", "  ", "a".repeat(101)}) {
            assertThrows(InvalidParameterException.class,
                    () -> service.createProduct(authentication, organizationId, categoryId, identifier, "Laptop", null));
        }
        for (String name : new String[]{null, "", "  ", "a".repeat(256)}) {
            assertThrows(InvalidParameterException.class,
                    () -> service.createProduct(authentication, organizationId, categoryId, "SKU-1", name, null));
        }
        verifyNoInteractions(products, organizations, categories);
    }

    private Product create() {
        return service.createProduct(authentication, organizationId, categoryId, "SKU-1", "Laptop", "Description");
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN", "EDITOR"})
    void permittedRolesCanUpdateProductDetails(MembershipRole role) {
        allow(role);
        UUID productId = UUID.randomUUID();
        Product product = new Product(organization, category, "SKU-1", "Old name", "Old description");
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));

        assertSame(product, service.updateProduct(organizationId, productId, "New name", null, authentication));

        assertEquals("New name", product.getName());
        assertNull(product.getDescription());
        assertEquals("SKU-1", product.getIdentifier());
        assertSame(organization, product.getOrganization());
        assertSame(category, product.getCategory());
        verify(products).flush();
    }

    @Test
    void invalidUpdateDoesNotMutateProduct() {
        allow(MembershipRole.OWNER);
        UUID productId = UUID.randomUUID();
        Product product = new Product(organization, category, "SKU-1", "Old name", "Old description");
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));

        assertThrows(InvalidParameterException.class,
                () -> service.updateProduct(organizationId, productId, "  ", "Changed", authentication));
        assertEquals("Old name", product.getName());
        assertEquals("Old description", product.getDescription());
        verify(products, never()).flush();
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void deleteEnforcesRolePermissions(MembershipRole role) {
        allow(role);
        UUID productId = UUID.randomUUID();
        if (role == MembershipRole.OWNER || role == MembershipRole.ADMIN) {
            Product product = new Product(organization, category, "SKU-1", "Laptop", null);
            when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));
            service.deleteProduct(organizationId, productId, authentication);
            verify(products).delete(product);
        } else {
            assertThrows(AccessDeniedException.class,
                    () -> service.deleteProduct(organizationId, productId, authentication));
            verifyNoInteractions(products);
        }
    }

    @Test
    void updateAndDeleteRejectProductOutsideRequestedOrganization() {
        allow(MembershipRole.OWNER);
        UUID productId = UUID.randomUUID();
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.empty());

        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.updateProduct(organizationId, productId, "New name", null, authentication))
                .getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.deleteProduct(organizationId, productId, authentication)).getStatusCode().value());
        verify(products, never()).delete(any(Product.class));
        verify(products, never()).flush();
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN", "EDITOR"})
    void permittedRolesCanReadProductInTheirOrganization(MembershipRole role) {
        allow(role);
        UUID productId = UUID.randomUUID();
        Product product = new Product(organization, category, "SKU-1", "Laptop", null);
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));

        assertSame(product, service.getProductById(organizationId, productId, authentication));

        verify(products).findByOrganization_IdAndId(organizationId, productId);
        verifyNoMoreInteractions(products);
    }

    @Test
    void viewerCannotReadProduct() {
        allow(MembershipRole.VIEWER);
        assertThrows(AccessDeniedException.class,
                () -> service.getProductById(organizationId, UUID.randomUUID(), authentication));
        verifyNoInteractions(products);
    }

    @Test
    void nonMemberCannotReadProduct() {
        assertThrows(AccessDeniedException.class,
                () -> service.getProductById(organizationId, UUID.randomUUID(), authentication));
        verifyNoInteractions(products);
    }

    @Test
    void missingProductInRequestedOrganizationReturns404() {
        allow(MembershipRole.OWNER);
        UUID productId = UUID.randomUUID();
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.empty());

        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.getProductById(organizationId, productId, authentication)).getStatusCode().value());
        verify(products).findByOrganization_IdAndId(organizationId, productId);
        verifyNoMoreInteractions(products);
    }

    @Test
    void readRejectsInvalidIdsAndAuthenticationBeforeDatabaseAccess() {
        UUID productId = UUID.randomUUID();
        for (UUID invalid : new UUID[]{null, new UUID(0, 0)}) {
            assertThrows(InvalidParameterException.class,
                    () -> service.getProductById(invalid, productId, authentication));
            assertThrows(InvalidParameterException.class,
                    () -> service.getProductById(organizationId, invalid, authentication));
        }
        Authentication anonymous = new org.springframework.security.authentication.AnonymousAuthenticationToken(
                "key", userId.toString(),
                org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        for (Authentication invalid : new Authentication[]{null, anonymous,
                UsernamePasswordAuthenticationToken.unauthenticated(userId.toString(), null),
                UsernamePasswordAuthenticationToken.authenticated("invalid-uuid", null, List.of())}) {
            assertThrows(InvalidCredentialsException.class,
                    () -> service.getProductById(organizationId, productId, invalid));
        }
        verifyNoInteractions(products, memberships, organizations, categories, users);
    }

    private void allow(MembershipRole role) {
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(
                new Membership(new User("user@example.com", "hash"), organization, role)));
    }

    private void existingEntities() {
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization));
        when(categories.findById(categoryId)).thenReturn(Optional.of(category));
    }
}
