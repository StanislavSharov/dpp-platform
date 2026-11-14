package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.domain.BulkImportStatus;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BulkImportJobClaimServiceTest {
    private final BulkImportJobRepository repository = mock(BulkImportJobRepository.class);
    private final BulkImportJobClaimService service = new BulkImportJobClaimService(repository);

    private BulkImportJob job() {
        var job = new BulkImportJob(mock(Organization.class), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), Map.of("SKU", "product.identifier"), "file.csv");
        ReflectionTestUtils.setField(job, "id", UUID.randomUUID());
        when(repository.findNextClaimableForUpdate(any())).thenReturn(Optional.of(job));
        return job;
    }

    @Test
    void claimsNewJob() {
        var job = job();
        assertEquals(Optional.of(job.getId()), service.claimNextJob());
        assertEquals(BulkImportStatus.RUNNING, job.getStatus());
        assertEquals(1, job.getAttemptCount());
    }

    @Test
    void reclaimsExpiredJobUsingOldLeaseAndAllowsThirdAttempt() {
        var job = job();
        job.markRunning(Instant.now().plusSeconds(300));
        ReflectionTestUtils.setField(job, "attemptCount", 2);
        ReflectionTestUtils.setField(job, "leaseUntil", Instant.EPOCH);
        assertEquals(Optional.of(job.getId()), service.claimNextJob());
        assertEquals(3, job.getAttemptCount());
        assertTrue(job.getLeaseUntil().isAfter(Instant.now()));
    }

    @Test
    void marksExhaustedJobFailedWithoutStartingFourthAttempt() {
        var job = job();
        job.markRunning(Instant.now().plusSeconds(300));
        ReflectionTestUtils.setField(job, "attemptCount", 3);
        ReflectionTestUtils.setField(job, "leaseUntil", Instant.EPOCH);
        assertTrue(service.claimNextJob().isEmpty());
        assertEquals(BulkImportStatus.FAILED, job.getStatus());
        assertEquals("IMPORT_RETRY_EXHAUSTED", job.getErrorCode());
        assertEquals(3, job.getAttemptCount());
        assertNull(job.getLeaseUntil());
        assertNotNull(job.getCompletedAt());
    }

    @Test
    void rejectsActiveAndMissingOldLeaseWithoutChangingAttempt() {
        var job = job();
        job.markRunning(Instant.now().plusSeconds(300));
        assertThrows(IllegalStateException.class, () -> job.markRunning(Instant.now().plusSeconds(600)));
        ReflectionTestUtils.setField(job, "leaseUntil", null);
        assertThrows(IllegalStateException.class, () -> job.markRunning(Instant.now().plusSeconds(600)));
        assertEquals(1, job.getAttemptCount());
    }
}
