package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportStatus;
import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.ImportFileStorage;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class BulkImportWorker {
    private static final Logger log = LoggerFactory.getLogger(BulkImportWorker.class);
    private final BulkImportJobClaimService claims;
    private final BulkImportJobRepository jobs;
    private final ImportFileStorage storage;
    private final BulkImportService imports;
    private final ProductAuthorizationService authorization;
    private final TransactionTemplate transactions;

    public BulkImportWorker(BulkImportJobClaimService claims, BulkImportJobRepository jobs,
                            ImportFileStorage storage, BulkImportService imports,
                            ProductAuthorizationService authorization, PlatformTransactionManager transactionManager) {
        this.claims = claims;
        this.jobs = jobs;
        this.storage = storage;
        this.imports = imports;
        this.authorization = authorization;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${app.import.worker-delay:1000}")
    public void processNextJob() {
        var nextJobId = claims.claimNextJob();
        if (nextJobId.isEmpty()) return;
        UUID jobId = nextJobId.get();
        AtomicInteger attempt = new AtomicInteger(-1);
        String fileReference;
        try {
            fileReference = transactions.execute(status -> {
                var job = jobs.findByIdForUpdate(jobId)
                        .orElseThrow(() -> new IllegalStateException("Import job not found: " + jobId));
                if (job.getStatus() != BulkImportStatus.RUNNING) return null;
                attempt.set(job.getAttemptCount());
                // The identity comes only from the persisted job; permissions are checked against current membership.
                var authentication = new UsernamePasswordAuthenticationToken(job.getCreatedBy().toString(), null, List.of());
                if (!authorization.canCreate(job.getOrganization().getId(), authentication)) {
                    throw new AccessDeniedException("Import author no longer has permission to create products");
                }
                var previousContext = SecurityContextHolder.getContext();
                var workerContext = SecurityContextHolder.createEmptyContext();
                workerContext.setAuthentication(authentication);
                SecurityContextHolder.setContext(workerContext);
                try {
                    try (var input = storage.open(job.getFileReference())) {
                        imports.create(job.getOrganization().getId(), job.getCategoryId(),
                                job.getSchemaVersionId(), job.getMapping(), input);
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                    job.markCompleted();
                    return job.getFileReference();
                } finally {
                    SecurityContextHolder.setContext(previousContext);
                }
            });
        } catch (RuntimeException exception) {
            log.error("Import job {} failed", jobId, exception);
            if (attempt.get() >= 0) {
                try {
                    transactions.executeWithoutResult(status -> jobs.findByIdForUpdate(jobId).ifPresent(job -> {
                        if (job.getStatus() == BulkImportStatus.RUNNING && job.getAttemptCount() == attempt.get()) {
                            job.markFailed(exception instanceof AccessDeniedException ? "IMPORT_ACCESS_DENIED"
                                    : exception instanceof UncheckedIOException ? "IMPORT_FILE_ERROR" : "IMPORT_FAILED");
                        }
                    }));
                } catch (RuntimeException failureUpdateException) {
                    log.error("Could not record failure for import job {}", jobId, failureUpdateException);
                }
            }
            return;
        }
        if (fileReference != null) {
            try {
                storage.delete(fileReference);
            } catch (IOException | RuntimeException exception) {
                log.error("Import job {} completed, but its file could not be deleted", jobId, exception);
            }
        }
    }
}
