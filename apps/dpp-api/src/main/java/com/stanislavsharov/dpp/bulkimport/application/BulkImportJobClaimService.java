package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Component
public class BulkImportJobClaimService {

    private final BulkImportJobRepository bulkImportJobRepository;
    private final BulkImportJobService bulkImportJobService;


    public BulkImportJobClaimService (BulkImportJobRepository bulkImportJobRepository,
                                      BulkImportJobService bulkImportJobService) {
        this.bulkImportJobRepository = bulkImportJobRepository;
        this.bulkImportJobService = bulkImportJobService;

    }

    @Transactional
    Optional<UUID> claimNextJob() {
        BulkImportJob job = bulkImportJobRepository.findNextQueuedForUpdate();
        job.markRunning();
        return Optional.of(job.getId());
    }

    @Transactional
    public void processNextJob(){}

}
