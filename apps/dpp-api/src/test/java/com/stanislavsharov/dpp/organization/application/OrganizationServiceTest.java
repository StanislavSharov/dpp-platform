package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;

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
    @InjectMocks
    private OrganizationService service;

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
        when(repository.findById(id)).thenReturn(Optional.of(organization));

        service.delete(id);

        var order = inOrder(repository);
        order.verify(repository).findById(id);
        order.verify(repository).delete(organization);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void deleteMissingOrganizationDoesNotWrite() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(OrganizationNotFoundException.class, () -> service.delete(id));
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }
}
