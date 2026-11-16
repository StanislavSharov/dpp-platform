package com.stanislavsharov.dpp.passportschemaversion.application;

import com.stanislavsharov.dpp.passportschema.application.PassportSchemaAuthorizationService;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschema.persistence.PassportSchemaRepository;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.product_category.application.ProductCategoryAuthorizationService;
import com.stanislavsharov.dpp.systemuserroles.domain.SystemRole;
import com.stanislavsharov.dpp.systemuserroles.persistence.SystemUserRoleRepository;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PassportSchemaVersionServiceTest {
    private final PassportSchemaVersionRepository repository = mock(PassportSchemaVersionRepository.class);
    private final PassportSchemaRepository schemas = mock(PassportSchemaRepository.class);
    private final SystemUserRoleRepository systemRoles = mock(SystemUserRoleRepository.class);
    private final UUID schemaId = UUID.randomUUID(), id = UUID.randomUUID();
    private AnnotationConfigApplicationContext context;
    private PassportSchemaVersionService service;

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Config {}

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(Config.class);
        context.registerBean("passportSchemaVersionAuth", PassportSchemaVersionAuthorizationService.class,
                () -> new PassportSchemaVersionAuthorizationService(new PassportSchemaAuthorizationService(new ProductCategoryAuthorizationService(systemRoles))));
        context.registerBean(PassportSchemaVersionService.class, () -> new PassportSchemaVersionService(repository, schemas,
                new com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator(tools.jackson.databind.json.JsonMapper.builder().build())));
        context.refresh();
        service = context.getBean(PassportSchemaVersionService.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    private void authenticate(boolean admin) {
        UUID userId = UUID.randomUUID();
        when(systemRoles.existsByUser_IdAndRole(userId, SystemRole.SYSTEM_ADMIN)).thenReturn(admin);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                userId.toString(), null, admin ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN")) : List.of()));
    }

    @Test
    void systemAdminCreatesSequentialVersionsUnderParentLock() {
        authenticate(true);
        when(schemas.findByIdForUpdate(schemaId)).thenReturn(Optional.of(mock(PassportSchema.class)));
        when(repository.findMaxVersionNumber(schemaId)).thenReturn(0, 4);
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        assertEquals(1, service.create(schemaId, Map.of()).getVersionNumber());
        var order = inOrder(schemas, repository);
        order.verify(schemas).findByIdForUpdate(schemaId);
        order.verify(repository).findMaxVersionNumber(schemaId);
        assertEquals(5, service.create(schemaId, Map.of()).getVersionNumber());
    }

    @Test
    void regularUserCanReadButCannotCreate() {
        authenticate(false);
        PassportSchemaVersion version = new PassportSchemaVersion(mock(PassportSchema.class), 1, Map.of());
        when(schemas.existsById(schemaId)).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.of(version));
        when(repository.findAllBySchema_IdOrderByVersionNumberDesc(schemaId)).thenReturn(List.of(version));
        when(repository.findFirstBySchema_IdOrderByVersionNumberDesc(schemaId)).thenReturn(Optional.of(version));
        when(repository.findBySchema_IdAndVersionNumber(schemaId, 1)).thenReturn(Optional.of(version));
        assertSame(version, service.findById(id));
        assertEquals(List.of(version), service.findAll(schemaId));
        assertSame(version, service.findLatest(schemaId));
        assertSame(version, service.findByVersionNumber(schemaId, 1));
        assertThrows(AccessDeniedException.class, () -> service.create(schemaId, Map.of()));
        verify(repository, never()).saveAndFlush(any());
        verify(schemas, never()).findByIdForUpdate(any());
    }

    @Test
    void unauthenticatedUserCannotReadOrCreate() {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.AnonymousAuthenticationToken(
                        "test", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThrows(AccessDeniedException.class, () -> service.findById(id));
        assertThrows(AccessDeniedException.class, () -> service.create(schemaId, Map.of()));
        verifyNoInteractions(repository, schemas);
    }
}
