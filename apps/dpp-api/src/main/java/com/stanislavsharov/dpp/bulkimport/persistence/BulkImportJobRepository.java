package com.stanislavsharov.dpp.bulkimport.persistence;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BulkImportJobRepository extends JpaRepository<BulkImportJob, UUID> {
    boolean existsByFileReference(String fileReference);
}
