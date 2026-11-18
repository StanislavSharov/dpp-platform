package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.domain.UserNotFoundException;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.mockito.ArgumentCaptor;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {
    @Mock
    private OrganizationRepository repository;
    @Mock
    private UserRepository users;
    @Mock
    private MembershipRepository memberships;
    @Mock private ProductRepository products;
    @Mock private BulkImportJobRepository importJobs;
    @InjectMocks
    private OrganizationService service;

    @Test
    void findAllUsesAuthenticatedUserIdAndNeverLoadsAllOrganizations() {
        UUID userId = UUID.randomUUID();
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
        List<Organization> expected = List.of(new Organization("Mine", "mine"));
        when(repository.findAllByMemberUserId(userId)).thenReturn(expected);
        try {
            assertEquals(expected, service.findAll());
            verify(repository).findAllByMemberUserId(userId);
            verifyNoMoreInteractions(repository);
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void findAllRejectsUnverifiedOrInvalidAuthenticationBeforeQuerying() {
        var anonymous = new org.springframework.security.authentication.AnonymousAuthenticationToken(
                "key", UUID.randomUUID().toString(),
                org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        var authentications = new org.springframework.security.core.Authentication[]{
                null, anonymous,
                UsernamePasswordAuthenticationToken.unauthenticated(UUID.randomUUID().toString(), null),
                UsernamePasswordAuthenticationToken.authenticated("invalid-uuid", null, List.of())
        };
        try {
            for (var authentication : authentications) {
                org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);
                assertThrows(com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException.class, service::findAll);
            }
            verifyNoInteractions(repository);
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void createAssignsOwnerToAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of());
        User owner = new User("owner@example.com", "password-hash");
        when(users.findById(userId)).thenReturn(Optional.of(owner));
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Organization created = service.create("Company", "company", authentication);

        var captor = ArgumentCaptor.forClass(Membership.class);
        verify(memberships).save(captor.capture());
        assertSame(owner, captor.getValue().getUser());
        assertSame(created, captor.getValue().getOrganization());
        assertEquals(MembershipRole.OWNER, captor.getValue().getRole());
        assertEquals("Company", created.getName());
        assertEquals("company", created.getSlug());
    }

    @Test
    void missingOwnerCannotCreateOrganization() {
        UUID userId = UUID.randomUUID();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of());
        when(users.findById(userId)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.create("Company", "company", authentication));

        verify(repository, never()).save(any());
        verifyNoInteractions(memberships);
    }

    @Test
    void duplicateSlugDoesNotCreateMembership() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(UUID.randomUUID().toString(), null, List.of());
        when(repository.existsBySlug("company")).thenReturn(true);

        assertThrows(OrganizationAlreadyExistsException.class,
                () -> service.create("Company", "company", authentication));

        verify(repository, never()).save(any());
        verifyNoInteractions(users, memberships);
    }

    @Test
    void updateChangesAndReturnsExistingOrganization() {
        UUID id = UUID.randomUUID();
        Organization organization = new Organization("Old name", "old-slug");
        when(repository.findById(id)).thenReturn(Optional.of(organization));

        Organization result = service.update(id, "New name", "new-slug");

        assertSame(organization, result);
        assertEquals("New name", result.getName());
        assertEquals("new-slug", result.getSlug());
        verify(repository).existsBySlugAndIdNot("new-slug", id);
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateAllowsKeepingOwnSlug() {
        UUID id = UUID.randomUUID();
        Organization organization = new Organization("Old name", "same-slug");
        when(repository.findById(id)).thenReturn(Optional.of(organization));
        when(repository.existsBySlugAndIdNot("same-slug", id)).thenReturn(false);

        assertEquals("New name", service.update(id, "New name", "same-slug").getName());
        verify(repository).findById(id);
        verify(repository).existsBySlugAndIdNot("same-slug", id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateRejectsAnotherOrganizationsSlugWithoutChangingEntity() {
        UUID id = UUID.randomUUID();
        Organization organization = new Organization("Original", "original");
        when(repository.findById(id)).thenReturn(Optional.of(organization));
        when(repository.existsBySlugAndIdNot("taken", id)).thenReturn(true);

        assertThrows(OrganizationAlreadyExistsException.class,
                () -> service.update(id, "Changed", "taken"));

        assertEquals("Original", organization.getName());
        assertEquals("original", organization.getSlug());
        verify(repository).findById(id);
        verify(repository).existsBySlugAndIdNot("taken", id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateMissingOrganizationFailsBeforeCheckingSlug() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(OrganizationNotFoundException.class,
                () -> service.update(id, "Name", "slug"));
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void deleteRemovesExistingOrganization() {
        UUID id = UUID.randomUUID();
        Organization organization = new Organization("Name", "slug");
        when(repository.findByIdForUpdate(id)).thenReturn(Optional.of(organization));

        service.delete(id);

        var order = inOrder(repository, products, importJobs, memberships);
        order.verify(repository).findByIdForUpdate(id);
        order.verify(products).existsByOrganization_Id(id);
        order.verify(importJobs).existsByOrganization_Id(id);
        order.verify(memberships).deleteAllByOrganizationId(id);
        order.verify(repository).delete(organization);
        order.verify(repository).flush();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void deleteMissingOrganizationDoesNotWrite() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdForUpdate(id)).thenReturn(Optional.empty());

        assertThrows(OrganizationNotFoundException.class, () -> service.delete(id));
        verify(repository).findByIdForUpdate(id);
        verifyNoInteractions(products, importJobs, memberships);
        verifyNoMoreInteractions(repository);
    }
}
