package com.stanislavsharov.dpp.bulkimport.persistence;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BulkImportJobRepository extends JpaRepository<BulkImportJob, UUID> {
    java.util.Optional<BulkImportJob> findByOrganization_IdAndId(UUID organizationId, UUID id);
    boolean existsByFileReference(String fileReference);
}
