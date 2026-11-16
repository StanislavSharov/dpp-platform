package com.stanislavsharov.dpp.product_category.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.systemuserroles.domain.SystemRole;
import com.stanislavsharov.dpp.systemuserroles.persistence.SystemUserRoleRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductCategoryServiceTest {
    private final ProductCategoryRepository repository = mock(ProductCategoryRepository.class);
    private final SystemUserRoleRepository systemRoles = mock(SystemUserRoleRepository.class);
    private final ProductCategoryAuthorizationService authorization = new ProductCategoryAuthorizationService(systemRoles);
    private final UUID id = UUID.randomUUID();
    private final ProductCategory category = new ProductCategory("CODE", "Name");
    private AnnotationConfigApplicationContext context;
    private ProductCategoryService service;

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class SecurityConfiguration {}

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(SecurityConfiguration.class);
        context.registerBean("productCategoryAuth", ProductCategoryAuthorizationService.class, () -> authorization);
        context.registerBean(ProductCategoryService.class, () -> new ProductCategoryService(repository));
        context.refresh();
        service = context.getBean(ProductCategoryService.class);
        authenticate("ROLE_ADMIN");
        ReflectionTestUtils.setField(category, "id", id);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void adminCreatesCategory() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ProductCategory result = service.createCategory("CODE", "Name");
        assertEquals("CODE", result.getCode());
        assertEquals("Name", result.getName());
        assertTrue(result.isActive());
        verify(repository).saveAndFlush(result);
    }

    @Test
    void duplicateCodeIsConflict() {
        when(repository.findByCode("CODE")).thenReturn(Optional.of(category));
        assertStatus(409, () -> service.createCategory("CODE", "Name"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentDuplicateIsConflict() {
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("unique"));
        assertStatus(409, () -> service.createCategory("CODE", "Name"));
    }

    @Test
    void updateChangesNameAndActiveButPreservesCode() {
        existingCategory();
        assertSame(category, service.updateCategory(id, "Updated", false));
        assertEquals("Updated", category.getName());
        assertEquals("CODE", category.getCode());
        verify(repository, never()).findByCode(anyString());
        assertFalse(category.isActive());
        verify(repository).flush();
    }

    @Test
    void repeatedUpdatesKeepOriginalCode() {
        existingCategory();
        service.updateCategory(id, "First update", false);
        service.updateCategory(id, "Second update", true);
        assertEquals("CODE", category.getCode());
        assertEquals("Second update", category.getName());
        assertTrue(category.isActive());
        verify(repository, never()).findByCode(anyString());
    }

    @Test
    void deleteUnusedCategory() {
        existingCategory();
        service.deleteCategory(id);
        verify(repository).delete(category);
        verify(repository).flush();
    }

    @Test
    void deleteUsedCategoryIsConflict() {
        existingCategory();
        when(repository.isUsedByProducts(id)).thenReturn(true);
        assertStatus(409, () -> service.deleteCategory(id));
        verify(repository, never()).delete(any());
    }

    @Test
    void concurrentProductReferenceIsConflict() {
        existingCategory();
        doThrow(new DataIntegrityViolationException("foreign key")).when(repository).flush();
        assertStatus(409, () -> service.deleteCategory(id));
    }

    @Test
    void missingCategoryReturns404ForReadUpdateAndDelete() {
        assertStatus(404, () -> service.getCategoryById(id));
        assertStatus(404, () -> service.updateCategory(id, "Name", true));
        assertStatus(404, () -> service.deleteCategory(id));
    }

    @Test
    void ordinaryUserReadsSharedCategories() {
        authenticate();
        existingCategory();
        when(repository.findAll()).thenReturn(List.of(category));
        assertEquals(List.of(category), service.findAll());
        assertSame(category, service.getCategoryById(id));
    }

    @Test
    void noCategoriesReturnsEmptyList() {
        authenticate();
        when(repository.findAll()).thenReturn(List.of());
        assertTrue(service.findAll().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_USER", "OWNER", "ADMIN", "EDITOR", "VIEWER"})
    void organizationRoleDoesNotGrantGlobalWriteAccess(String authority) {
        authenticate(authority);
        assertThrows(AccessDeniedException.class, () -> service.createCategory("CODE", "Name"));
        assertThrows(AccessDeniedException.class, () -> service.updateCategory(id, "Name", false));
        assertThrows(AccessDeniedException.class, () -> service.deleteCategory(id));
        verifyNoInteractions(repository);
    }

    @Test
    void invalidAuthenticationIsDenied() {
        Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymous",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        for (Authentication authentication : new Authentication[]{null, anonymous,
                UsernamePasswordAuthenticationToken.unauthenticated(UUID.randomUUID().toString(), null),
                UsernamePasswordAuthenticationToken.authenticated("invalid", null,
                        AuthorityUtils.createAuthorityList("ROLE_ADMIN"))}) {
            assertFalse(authorization.canFindAll(authentication));
            assertFalse(authorization.canFindById(id, authentication));
            assertFalse(authorization.canCreate(authentication));
            assertFalse(authorization.canUpdate(id, authentication));
            assertFalse(authorization.canDelete(id, authentication));
        }
    }

    @Test
    void invalidIdsCannotReachRepository() {
        for (UUID invalid : new UUID[]{null, new UUID(0, 0)}) {
            assertThrows(AccessDeniedException.class, () -> service.getCategoryById(invalid));
            assertThrows(AccessDeniedException.class, () -> service.updateCategory(invalid, "Name", true));
            assertThrows(AccessDeniedException.class, () -> service.deleteCategory(invalid));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void invalidDetailsAreRejectedBeforeDatabaseAccess() {
        for (String code : new String[]{null, "", " ", "x".repeat(51)}) {
            assertThrows(InvalidParameterException.class, () -> service.createCategory(code, "Name"));
        }
        for (String name : new String[]{null, "", " ", "x".repeat(101)}) {
            assertThrows(InvalidParameterException.class, () -> service.createCategory("CODE", name));
            assertThrows(InvalidParameterException.class, () -> service.updateCategory(id, name, true));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void entityValidatesBeforeMutatingFields() {
        assertThrows(IllegalArgumentException.class, () -> new ProductCategory(" ", "Name"));
        assertThrows(IllegalArgumentException.class, () -> new ProductCategory("CODE", "x".repeat(101)));
        assertThrows(IllegalArgumentException.class, () -> category.updateDetails("x".repeat(101), false));
        assertEquals("Name", category.getName());
        assertEquals("CODE", category.getCode());
        assertTrue(category.isActive());
    }

    private void authenticate(String... authorities) {
        UUID userId = UUID.randomUUID();
        when(systemRoles.existsByUser_IdAndRole(userId, SystemRole.SYSTEM_ADMIN))
                .thenReturn(java.util.Arrays.asList(authorities).contains("ROLE_ADMIN"));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                userId.toString(), null, AuthorityUtils.createAuthorityList(authorities)));
    }

    private void existingCategory() {
        when(repository.findById(id)).thenReturn(Optional.of(category));
    }

    private void assertStatus(int status, org.junit.jupiter.api.function.Executable operation) {
        assertEquals(status, assertThrows(ResponseStatusException.class, operation).getStatusCode().value());
    }
}
