package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.domain.BulkImportStatus;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.ImportFileStorage;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayInputStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BulkImportJobServiceTest {
    private final BulkImportJobRepository jobs = mock(BulkImportJobRepository.class);
    private final ImportFileStorage storage = mock(ImportFileStorage.class);
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final PassportSchemaVersionRepository versions = mock(PassportSchemaVersionRepository.class);
    private final BulkImportJobService service = new BulkImportJobService(jobs, storage, organizations, versions,
            new com.stanislavsharov.dpp.bulkimport.api.BulkImportJobMapper());
    private final UUID organizationId = UUID.randomUUID(), categoryId = UUID.randomUUID(),
            schemaId = UUID.randomUUID(), userId = UUID.randomUUID();
    private final Map<String, String> mapping = Map.of("SKU", "product.identifier", "Name", "product.name");
    private final ByteArrayInputStream input = new ByteArrayInputStream(new byte[]{1});

    @BeforeEach
    void setup() throws Exception {
        var category = mock(ProductCategory.class);
        when(category.getId()).thenReturn(categoryId);
        when(organizations.findById(organizationId)).thenReturn(Optional.of(new Organization("Test", "test")));
        when(versions.findById(schemaId)).thenReturn(Optional.of(new PassportSchemaVersion(
                new PassportSchema(category, "test", "Test"), 1, Map.of())));
        when(storage.save(input)).thenReturn("saved.csv");
        when(jobs.saveAndFlush(any())).thenAnswer(invocation -> {
            BulkImportJob job = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(job, "id", schemaId);
            org.springframework.test.util.ReflectionTestUtils.setField(job, "createdAt", java.time.Instant.EPOCH);
            return job;
        });
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId.toString(), "", List.of()));
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void cleanup() {
        TransactionSynchronizationManager.clearSynchronization();
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesQueuedJobWithAuthenticatedAuthorAndStorageReference() throws Exception {
        var response = service.submit(organizationId, categoryId, schemaId, mapping, input);
        assertEquals(schemaId, response.id());
        assertEquals(java.time.Instant.EPOCH, response.createdAt());
        assertEquals(BulkImportStatus.QUEUED, response.status());
        assertEquals(0, response.processedRows());
        assertNull(response.totalRows());
        assertNull(response.errorCode());
        assertNull(response.startedAt());
        assertNull(response.completedAt());
        var saved = org.mockito.ArgumentCaptor.forClass(BulkImportJob.class);
        verify(jobs).saveAndFlush(saved.capture());
        assertEquals(userId, saved.getValue().getCreatedBy());
        assertEquals("saved.csv", saved.getValue().getFileReference());
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage, never()).delete(anyString());
    }

    @Test
    void cleansFileOnRollbackEvenAfterSaveReturns() throws Exception {
        service.submit(organizationId, categoryId, schemaId, mapping, input);
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);
        verify(storage).delete("saved.csv");
    }

    @Test
    void repositoryFailureRetainsOriginalExceptionAndRegistersCleanup() throws Exception {
        var failure = new IllegalStateException("Database failure");
        doThrow(failure).when(jobs).saveAndFlush(any());
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> service.submit(organizationId, categoryId, schemaId, mapping, input)));
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);
        verify(storage).delete("saved.csv");
    }

    @Test
    void rejectsCategoryMismatchAndUnknownMappingBeforeSavingFile() {
        assertThrows(InvalidParameterException.class,
                () -> service.submit(organizationId, UUID.randomUUID(), schemaId, mapping, input));
        var invalidMapping = new HashMap<>(mapping);
        invalidMapping.put("Voltage", "passport.missing");
        assertThrows(InvalidParameterException.class,
                () -> service.submit(organizationId, categoryId, schemaId, invalidMapping, input));
        verifyNoInteractions(storage, jobs);
    }

    private void complete(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(callback -> callback.afterCompletion(status));
    }
}
