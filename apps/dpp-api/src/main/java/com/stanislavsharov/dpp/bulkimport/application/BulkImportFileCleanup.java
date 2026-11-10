package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.persistence.BulkImportJobRepository;
import com.stanislavsharov.dpp.bulkimport.storage.LocalImportFileStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

@Component
public class BulkImportFileCleanup {
    private static final Logger log = LoggerFactory.getLogger(BulkImportFileCleanup.class);
    private final LocalImportFileStorage storage;
    private final BulkImportJobRepository jobs;
    private final Duration minimumAge;

    public BulkImportFileCleanup(LocalImportFileStorage storage, BulkImportJobRepository jobs,
                                 @Value("${app.import.cleanup-min-age:PT24H}") Duration minimumAge) {
        if (minimumAge == null || minimumAge.isNegative() || minimumAge.isZero()) {
            throw new IllegalArgumentException("Import cleanup minimum age must be positive");
        }
        this.storage = storage;
        this.jobs = jobs;
        this.minimumAge = minimumAge;
    }

    @Scheduled(fixedDelayString = "${app.import.cleanup-delay:PT1H}",
            initialDelayString = "${app.import.cleanup-initial-delay:PT1M}")
    public void cleanup() {
        try {
            int deleted = storage.deleteAbandonedFiles(Instant.now().minus(minimumAge), jobs::existsByFileReference);
            if (deleted > 0) log.info("Removed {} abandoned import files", deleted);
        } catch (IOException | RuntimeException exception) {
            log.error("Import file cleanup stopped; remaining files will be checked on the next run", exception);
        }
    }
}
