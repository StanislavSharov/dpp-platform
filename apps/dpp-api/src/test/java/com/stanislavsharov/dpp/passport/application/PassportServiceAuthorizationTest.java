package com.stanislavsharov.dpp.passport.application;

import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.domain.PassportStatus;
import com.stanislavsharov.dpp.passportdraft.persistence.PassportDraftRepository;
import com.stanislavsharov.dpp.passport.api.PassportController;
import com.stanislavsharov.dpp.passport.api.PassportMapper;
import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PassportServiceAuthorizationTest {
    private final PassportRepository repository = mock(PassportRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final PassportDraftRepository drafts = mock(PassportDraftRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final UUID userId = UUID.randomUUID(), organizationId = UUID.randomUUID(),
            productId = UUID.randomUUID(), id = UUID.randomUUID();
    private AnnotationConfigApplicationContext context;
    private PassportService service;

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Config {}

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(Config.class);
        context.registerBean("passportAuth", PassportAuthorizationService.class,
                () -> new PassportAuthorizationService(new ProductAuthorizationService(memberships)));
        context.registerBean(PassportService.class, () -> new PassportService(repository, products, drafts));
        context.refresh();
        service = context.getBean(PassportService.class);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void enforcesRoleMatrix(MembershipRole role) {
        Membership membership = mock(Membership.class);
        when(membership.getRole()).thenReturn(role);
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(membership));
        Product product = mock(Product.class);
        when(product.getId()).thenReturn(productId);
        Passport passport = new Passport(product);
        when(products.findByOrganizationIdAndIdForUpdate(organizationId, productId)).thenReturn(Optional.of(product));
        when(repository.findByProduct_Organization_IdAndId(organizationId, id)).thenReturn(Optional.of(passport));
        when(repository.findByOrganizationIdAndIdForUpdate(organizationId, id)).thenReturn(Optional.of(passport));
        when(repository.findByProduct_Organization_IdAndProduct_Id(organizationId, productId)).thenReturn(Optional.of(passport));
        when(repository.findAllByProduct_Organization_Id(organizationId)).thenReturn(List.of(passport));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertSame(passport, service.findById(organizationId, id));
        assertSame(passport, service.findByProductId(organizationId, productId));
        assertEquals(List.of(passport), service.findAll(organizationId));
        if (role == MembershipRole.VIEWER) {
            assertThrows(AccessDeniedException.class, () -> service.create(organizationId, productId));
            assertThrows(AccessDeniedException.class, () -> service.getOrCreate(organizationId, productId));
            verify(repository, never()).saveAndFlush(any());
        } else {
            assertSame(product, service.create(organizationId, productId).getProduct());
            assertSame(passport, service.getOrCreate(organizationId, productId));
        }
        if (role == MembershipRole.OWNER || role == MembershipRole.ADMIN) {
            service.delete(organizationId, id);
            verify(repository).delete(passport);
            verify(repository).flush();
        } else {
            assertThrows(AccessDeniedException.class, () -> service.delete(organizationId, id));
            verify(repository, never()).delete(any());
        }
        assertThrows(AccessDeniedException.class, () -> service.findById(UUID.randomUUID(), id));
    }

    @Test
    void nonMemberCannotAccessAnyOperation() {
        assertThrows(AccessDeniedException.class, () -> service.create(organizationId, productId));
        assertThrows(AccessDeniedException.class, () -> service.getOrCreate(organizationId, productId));
        assertThrows(AccessDeniedException.class, () -> service.findById(organizationId, id));
        assertThrows(AccessDeniedException.class, () -> service.findByProductId(organizationId, productId));
        assertThrows(AccessDeniedException.class, () -> service.findAll(organizationId));
        assertThrows(AccessDeniedException.class, () -> service.delete(organizationId, id));
        verifyNoInteractions(repository, products, drafts);
    }

    @ParameterizedTest
    @EnumSource(PassportStatus.class)
    void deletionRespectsStatusAndDrafts(PassportStatus passportStatus) throws Exception {
        Membership member = mock(Membership.class);
        when(member.getRole()).thenReturn(MembershipRole.OWNER);
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(member));
        Passport passport = new Passport(mock(Product.class));
        ReflectionTestUtils.setField(passport, "status", passportStatus);
        when(repository.findByOrganizationIdAndIdForUpdate(organizationId, id)).thenReturn(Optional.of(passport));
        var mvc = MockMvcBuilders.standaloneSetup(new PassportController(service, new PassportMapper(), new com.stanislavsharov.dpp.passport.qr.QrCodeService(), "https://example.com"))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(delete("/api/passports/{id}", id).param("organizationId", organizationId.toString()))
                .andExpect(passportStatus == PassportStatus.DRAFT ? status().isNoContent() : status().isConflict());
        if (passportStatus == PassportStatus.DRAFT) {
            verify(repository).delete(passport);
            verify(repository).flush();
            clearInvocations(repository);
            when(drafts.existsByPassport_Id(id)).thenReturn(true);
            mvc.perform(delete("/api/passports/{id}", id).param("organizationId", organizationId.toString()))
                    .andExpect(status().isConflict());
        }
        verify(repository, never()).delete(any());
        verify(repository, never()).flush();
    }

    @Test
    void missingOrForeignPassportAndNonMemberHaveExpectedHttpStatus() throws Exception {
        Membership member = mock(Membership.class);
        when(member.getRole()).thenReturn(MembershipRole.OWNER);
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(member));
        var mvc = MockMvcBuilders.standaloneSetup(new PassportController(service, new PassportMapper(), new com.stanislavsharov.dpp.passport.qr.QrCodeService(), "https://example.com"))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(delete("/api/passports/{id}", id).param("organizationId", organizationId.toString()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/passports/{id}", id).param("organizationId", UUID.randomUUID().toString()))
                .andExpect(status().isForbidden());
        verify(repository, never()).delete(any());
        verifyNoInteractions(drafts);
    }
}
