package com.stanislavsharov.dpp.product.application;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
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
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final ProductCategoryRepository categories = mock(ProductCategoryRepository.class);
    private final ProductService target = new ProductService(organizations, products, categories);
    private ProductService service;
    private AnnotationConfigApplicationContext context;

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityConfiguration {}

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(MethodSecurityConfiguration.class);
        context.registerBean("productAuth", ProductAuthorizationService.class,
                () -> new ProductAuthorizationService(memberships));
        context.registerBean(ProductService.class, () -> target);
        context.refresh();
        service = context.getBean(ProductService.class);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private final Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of());
    private final Organization organization = new Organization("Organization", "organization");
    private final ProductCategory category = new ProductCategory("ELECTRONICS", "Electronics");

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN", "EDITOR"})
    void permittedRolesCreateProduct(MembershipRole role) {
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
    }

    @Test
    void viewerCannotCreateProduct() {
        allow(MembershipRole.VIEWER);
        assertThrows(AccessDeniedException.class, this::create);
        verifyNoInteractions(products, organizations, categories);
    }

    @Test
    void nonMemberCannotCreateProduct() {
        assertThrows(AccessDeniedException.class, this::create);
        verify(memberships).findByUser_IdAndOrganization_Id(userId, organizationId);
        verifyNoInteractions(products, organizations, categories);
    }

    @Test
    void rejectsMissingAuthenticationBeforeDatabaseAccess() {
        SecurityContextHolder.clearContext();
        // SpEL wraps the missing SecurityContext authentication exception.
        Throwable failure = assertThrows(IllegalArgumentException.class, this::create);
        while (failure.getCause() != null) {
            failure = failure.getCause();
        }
        assertInstanceOf(AuthenticationCredentialsNotFoundException.class, failure);
        verifyNoInteractions(products, organizations, categories, memberships);
    }

    @Test
    void createValidatesIds() {
        assertThrows(InvalidParameterException.class,
                () -> target.createProduct(authentication, null, categoryId, "SKU-1", "Laptop", null));
        allow(MembershipRole.OWNER);
        assertThrows(InvalidParameterException.class,
                () -> service.createProduct(authentication, organizationId, null, "SKU-1", "Laptop", null));
        verifyNoInteractions(products, organizations, categories);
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
    @EnumSource(MembershipRole.class)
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
    void viewerCannotUpdateProduct() {
        allow(MembershipRole.VIEWER);
        assertThrows(AccessDeniedException.class,
                () -> service.updateProduct(organizationId, UUID.randomUUID(), "Changed", null, authentication));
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
    void readValidatesIdsBeforeProductLookup() {
        UUID productId = UUID.randomUUID();
        for (UUID invalid : new UUID[]{null, new UUID(0, 0)}) {
            assertThrows(InvalidParameterException.class,
                    () -> target.getProductById(invalid, productId, authentication));
            assertThrows(InvalidParameterException.class,
                    () -> target.getProductById(organizationId, invalid, authentication));
        }
        verifyNoInteractions(products, memberships, organizations, categories);
    }

    @Test
    void invalidAuthenticationCannotAccessAnyOperation() {
        Authentication anonymous = new org.springframework.security.authentication.AnonymousAuthenticationToken(
                "key", userId.toString(),
                org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        for (Authentication invalid : new Authentication[]{anonymous,
                UsernamePasswordAuthenticationToken.unauthenticated(userId.toString(), null),
                UsernamePasswordAuthenticationToken.authenticated("invalid-uuid", null, List.of())}) {
            SecurityContextHolder.getContext().setAuthentication(invalid);
            assertAllOperationsDenied();
        }
        verifyNoInteractions(products, memberships, organizations, categories);
    }

    @Test
    void nonMemberCannotAccessAnyOperationEvenWithAnotherUsersArgument() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(UUID.randomUUID().toString(), null, List.of()));
        allow(MembershipRole.OWNER);
        assertAllOperationsDenied();
        verifyNoInteractions(products, organizations, categories);
    }

    private void assertAllOperationsDenied() {
        UUID productId = UUID.randomUUID();
        assertThrows(AccessDeniedException.class, this::create);
        assertThrows(AccessDeniedException.class, () -> service.findAll(organizationId, authentication));
        assertThrows(AccessDeniedException.class, () -> service.getProductById(organizationId, productId, authentication));
        assertThrows(AccessDeniedException.class, () -> service.updateProduct(organizationId, productId, "Changed", null, authentication));
        assertThrows(AccessDeniedException.class, () -> service.deleteProduct(organizationId, productId, authentication));
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void allMemberRolesCanListOnlyRequestedOrganization(MembershipRole role) {
        allow(role);
        Product product = new Product(organization, category, "SKU-1", "Laptop", null);
        when(products.findAllByOrganization_Id(organizationId)).thenReturn(List.of(product));
        assertEquals(List.of(product), service.findAll(organizationId, authentication));
        verify(products).findAllByOrganization_Id(organizationId);
        verifyNoMoreInteractions(products);
        verify(memberships).findByUser_IdAndOrganization_Id(userId, organizationId);
    }

    @Test
    void memberSeesEmptyListWhenOrganizationHasNoProducts() {
        allow(MembershipRole.VIEWER);
        when(products.findAllByOrganization_Id(organizationId)).thenReturn(List.of());
        assertTrue(service.findAll(organizationId, authentication).isEmpty());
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
