package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.Duration;


@Component
public class BulkImportJobClaimService {

    private final BulkImportJobRepository bulkImportJobRepository;


    public BulkImportJobClaimService (BulkImportJobRepository bulkImportJobRepository) {
        this.bulkImportJobRepository = bulkImportJobRepository;

    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public Optional<UUID> claimNextJob() {
        Instant now = Instant.now();
        Optional<BulkImportJob> nextJob = bulkImportJobRepository.findNextClaimableForUpdate(now);

        if (nextJob.isEmpty()) {
            return Optional.empty();
        }

        BulkImportJob job = nextJob.get();
        if (job.getAttemptCount() >= 3) {
            job.markFailed("IMPORT_RETRY_EXHAUSTED");
            return Optional.empty();
        }
        job.markRunning(Instant.now().plus(Duration.ofMinutes(5)));
        return Optional.of(job.getId());
    }


}
