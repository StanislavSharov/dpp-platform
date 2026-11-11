package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.Duration;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Component
public class BulkImportJobClaimService {

    private final BulkImportJobRepository bulkImportJobRepository;
    private final BulkImportJobService bulkImportJobService;
    private final BulkImportService bulkImportService;


    public BulkImportJobClaimService (BulkImportJobRepository bulkImportJobRepository,
                                      BulkImportJobService bulkImportJobService,
                                      BulkImportService bulkImportService) {
        this.bulkImportJobRepository = bulkImportJobRepository;
        this.bulkImportJobService = bulkImportJobService;
        this.bulkImportService = bulkImportService;


    }

    @Transactional
    public Optional<UUID> claimNextJob() {
        Optional<BulkImportJob> nextJob = bulkImportJobRepository.findNextQueuedForUpdate();
        if (nextJob.isEmpty()) {
            return Optional.empty();
        }
        BulkImportJob job = nextJob.get();
        job.markRunning(Instant.now().plus(Duration.ofMinutes(5)));
        return Optional.of(job.getId());
    }


}
