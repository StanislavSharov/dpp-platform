package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.*;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.ImportFileStorage;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import org.junit.jupiter.api.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BulkImportWorkerTest {
    private final BulkImportJobClaimService claims = mock(BulkImportJobClaimService.class);
    private final BulkImportJobRepository jobs = mock(BulkImportJobRepository.class);
    private final ImportFileStorage storage = mock(ImportFileStorage.class);
    private final BulkImportService imports = mock(BulkImportService.class);
    private final ProductAuthorizationService authorization = mock(ProductAuthorizationService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final BulkImportWorker worker = new BulkImportWorker(claims, jobs, storage, imports, authorization, transactions);
    private final UUID id = UUID.randomUUID(), author = UUID.randomUUID(), orgId = UUID.randomUUID();
    private BulkImportJob job;

    @BeforeEach
    void setup() throws Exception {
        var org = mock(Organization.class);
        when(org.getId()).thenReturn(orgId);
        job = new BulkImportJob(org, author, UUID.randomUUID(), UUID.randomUUID(), Map.of("SKU", "product.identifier"), "file.csv");
        job.markRunning(Instant.now().plusSeconds(300));
        when(claims.claimNextJob()).thenReturn(Optional.of(id));
        when(jobs.findByIdForUpdate(id)).thenReturn(Optional.of(job));
        when(transactions.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        when(authorization.canCreate(eq(orgId), any())).thenReturn(true);
        when(storage.open("file.csv")).thenReturn(new ByteArrayInputStream(new byte[0]));
    }

    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void completesAndDeletesOnlyAfterCommitRestoringSecurityContext() throws Exception {
        var previous = SecurityContextHolder.getContext();
        when(imports.create(eq(orgId), any(), any(), anyMap(), any())).thenAnswer(invocation -> {
            assertEquals(author.toString(), SecurityContextHolder.getContext().getAuthentication().getName());
            return List.of();
        });
        worker.processNextJob();
        assertEquals(BulkImportStatus.COMPLETED, job.getStatus());
        assertSame(previous, SecurityContextHolder.getContext());
        var order = inOrder(transactions, storage);
        order.verify(transactions).getTransaction(any());
        order.verify(storage).open("file.csv");
        order.verify(transactions).commit(any());
        order.verify(storage).delete("file.csv");
    }

    @Test
    void rollsBackImportThenRecordsFailureInAnotherTransaction() throws Exception {
        when(imports.create(any(), any(), any(), anyMap(), any())).thenThrow(new IllegalArgumentException("bad CSV"));
        worker.processNextJob();
        assertEquals(BulkImportStatus.FAILED, job.getStatus());
        assertEquals("IMPORT_FAILED", job.getErrorCode());
        var order = inOrder(transactions);
        order.verify(transactions).getTransaction(any());
        order.verify(transactions).rollback(any());
        order.verify(transactions).getTransaction(any());
        order.verify(transactions).commit(any());
        verify(storage, never()).delete(anyString());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void revokedMembershipPreventsImport() throws Exception {
        when(authorization.canCreate(eq(orgId), any())).thenReturn(false);
        worker.processNextJob();
        assertEquals("IMPORT_ACCESS_DENIED", job.getErrorCode());
        verifyNoInteractions(imports, storage);
    }

    @Test
    void cleanupFailureDoesNotFailCompletedJob() throws Exception {
        doThrow(new IOException("Cannot delete")).when(storage).delete("file.csv");
        worker.processNextJob();
        assertEquals(BulkImportStatus.COMPLETED, job.getStatus());
        verify(transactions, never()).rollback(any());
    }

    @Test
    void emptyQueueDoesNothing() {
        when(claims.claimNextJob()).thenReturn(Optional.empty());
        worker.processNextJob();
        verifyNoInteractions(jobs, storage, imports, transactions);
    }
}
