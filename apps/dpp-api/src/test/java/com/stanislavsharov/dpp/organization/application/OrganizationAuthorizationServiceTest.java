package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;

import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.domain.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Uses real method-security proxies and authorization logic, with no database required. */
@SpringJUnitConfig(OrganizationAuthorizationServiceTest.Config.class)
class OrganizationAuthorizationServiceTest {
    private static final UUID USER_ID = UUID.fromString("d05f5070-4dad-4b4e-a8bb-e0141f93e4c1");
    private static final UUID ORGANIZATION_ID = UUID.fromString("58e53e4e-854a-4fc5-821f-a80614597976");

    @Autowired private OrganizationService service;
    @Autowired private MembershipRepository memberships;
    @Autowired private OrganizationRepository organizations;

    @BeforeEach
    void setUp() {
        reset(memberships, organizations);
        SecurityContextHolder.clearContext();
        authenticate(USER_ID);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0} with {1}: allowed={2}")
    @CsvSource({
            "READ, OWNER, true", "READ, ADMIN, true", "READ, EDITOR, true", "READ, VIEWER, true",
            "UPDATE, OWNER, true", "UPDATE, ADMIN, true", "UPDATE, EDITOR, false", "UPDATE, VIEWER, false",
            "DELETE, OWNER, true", "DELETE, ADMIN, false", "DELETE, EDITOR, false", "DELETE, VIEWER, false"
    })
    void enforcesRolePermissions(Action action, MembershipRole role, boolean allowed) {
        Organization organization = new Organization("Original", "original");
        when(memberships.findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID))
                .thenReturn(Optional.of(membership(organization, role)));

        if (allowed) {
            if (action == Action.DELETE) {
                when(organizations.findByIdForUpdate(ORGANIZATION_ID)).thenReturn(Optional.of(organization));
            } else {
                when(organizations.findById(ORGANIZATION_ID)).thenReturn(Optional.of(organization));
            }
            assertDoesNotThrow(() -> invoke(action, ORGANIZATION_ID));
            if (action == Action.DELETE) {
                verify(organizations).findByIdForUpdate(ORGANIZATION_ID);
            } else {
                verify(organizations).findById(ORGANIZATION_ID);
            }
            switch (action) {
                case READ -> assertEquals("Original", organization.getName());
                case UPDATE -> {
                    assertEquals("Updated", organization.getName());
                    assertEquals("updated", organization.getSlug());
                    verify(organizations).existsBySlugAndIdNot("updated", ORGANIZATION_ID);
                }
                case DELETE -> {
                    verify(memberships).deleteAllByOrganizationId(ORGANIZATION_ID);
                    verify(organizations).delete(organization);
                    verify(organizations).flush();
                }
            }
            verifyNoMoreInteractions(organizations);
        } else {
            assertThrows(AccessDeniedException.class, () -> invoke(action, ORGANIZATION_ID));
            verifyNoInteractions(organizations);
            assertEquals("Original", organization.getName());
        }
        verify(memberships).findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID);
        verifyNoMoreInteractions(memberships);
    }

    @ParameterizedTest
    @EnumSource(Action.class)
    void nonMemberIsDeniedBeforeOrganizationAccess(Action action) {
        when(memberships.findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> invoke(action, ORGANIZATION_ID));

        verify(memberships).findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID);
        verifyNoInteractions(organizations);
    }

    @ParameterizedTest
    @EnumSource(Action.class)
    void ownershipOfAnotherOrganizationDoesNotGrantAccess(Action action) {
        UUID otherOrganizationId = UUID.randomUUID();
        when(memberships.findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID))
                .thenReturn(Optional.of(membership(new Organization("Owned", "owned"), MembershipRole.OWNER)));
        when(memberships.findByUser_IdAndOrganization_Id(USER_ID, otherOrganizationId))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> invoke(action, otherOrganizationId));

        verify(memberships).findByUser_IdAndOrganization_Id(USER_ID, otherOrganizationId);
        verify(memberships, never()).findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID);
        verifyNoInteractions(organizations);
    }

    @ParameterizedTest
    @EnumSource(Action.class)
    void anotherUsersMembershipDoesNotGrantAccess(Action action) {
        UUID otherUserId = UUID.randomUUID();
        when(memberships.findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID))
                .thenReturn(Optional.of(membership(new Organization("Owned", "owned"), MembershipRole.OWNER)));
        when(memberships.findByUser_IdAndOrganization_Id(otherUserId, ORGANIZATION_ID))
                .thenReturn(Optional.empty());
        authenticate(otherUserId);

        assertThrows(AccessDeniedException.class, () -> invoke(action, ORGANIZATION_ID));

        verify(memberships).findByUser_IdAndOrganization_Id(otherUserId, ORGANIZATION_ID);
        verify(memberships, never()).findByUser_IdAndOrganization_Id(USER_ID, ORGANIZATION_ID);
        verifyNoInteractions(organizations);
    }

    private void invoke(Action action, UUID organizationId) {
        switch (action) {
            case READ -> assertNotNull(service.findById(organizationId));
            case UPDATE -> assertNotNull(service.update(organizationId, "Updated", "updated"));
            case DELETE -> service.delete(organizationId);
        }
    }

    private Membership membership(Organization organization, MembershipRole role) {
        return new Membership(new User("member@example.com", "password-hash"), organization, role);
    }

    private void authenticate(UUID userId) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
    }

    enum Action { READ, UPDATE, DELETE }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    @Import({OrganizationService.class, OrganizationAuthorizationService.class})
    static class Config {
        @Bean ProductRepository products() { return mock(ProductRepository.class); }
        @Bean BulkImportJobRepository importJobs() { return mock(BulkImportJobRepository.class); }
        @Bean
        com.stanislavsharov.dpp.user.persistence.UserRepository users() {
            return mock(com.stanislavsharov.dpp.user.persistence.UserRepository.class);
        }

        @Bean
        MembershipRepository memberships() { return mock(MembershipRepository.class); }

        @Bean
        OrganizationRepository organizations() { return mock(OrganizationRepository.class); }
    }
}
