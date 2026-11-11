package com.stanislavsharov.dpp.bulkimport.application;


import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.ImportFileStorage;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

@Component
public class BulkImportWorker {

    private final BulkImportJobClaimService bulkImportJobClaimService;
    private final BulkImportJobRepository bulkImportJobRepository;
    private final ImportFileStorage importFileStorage;
    private final BulkImportService bulkImportService;
    private final TransactionTemplate transactionTemplate;

    public BulkImportWorker (BulkImportJobClaimService bulkImportJobClaimService,
                             BulkImportJobRepository bulkImportJobRepository,
                             ImportFileStorage importFileStorage,
                             BulkImportService bulkImportServic,
                             TransactionTemplate transactionTemplate) {

        this.bulkImportJobClaimService = bulkImportJobClaimService;
        this.bulkImportJobRepository = bulkImportJobRepository;
        this.bulkImportService = bulkImportServic;
        this.importFileStorage = importFileStorage;
        this.transactionTemplate = transactionTemplate;

    }
/*отримати job, взяти csv, виконати лоігку сервісу і передати туди csv    .останнє змінити або видалити виконану job*/
    @Scheduled(fixedDelayString = "${app.import.worker-delay:1000}")
    public void processNextJob() {
        Optional<UUID> nextJobId = bulkImportJobClaimService.claimNextJob();

        if(nextJobId.isEmpty()){
            return;
        }

        UUID jobId = nextJobId.get();

        transactionTemplate.executeWithoutResult(
                transactionStatus -> {
                    BulkImportJob job = bulkImportJobRepository.findById(jobId).orElseThrow(() -> new IllegalStateException("Job not found: " + jobId));
                    try (InputStream openFile = importFileStorage.open(job.getFileReference())) {


                        bulkImportService.create(job.getOrganization().getId(), job.getCategoryId(),
                                job.getSchemaVersionId(), job.getMapping(), openFile);

                        job.markCompleted();;
                    }catch ( Exception error) {
                        job.markFailed(error.getMessage());
                    }
                }
        );


    }

}
