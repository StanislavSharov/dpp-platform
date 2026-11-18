package com.stanislavsharov.dpp.bulkimport.persistence;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BulkImportJobRepository extends JpaRepository<BulkImportJob, UUID> {
    boolean existsByOrganization_Id(UUID organizationId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select job from BulkImportJob job where job.id = :id")
    Optional<BulkImportJob> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
    java.util.Optional<BulkImportJob> findByOrganization_IdAndId(UUID organizationId, UUID id);
    boolean existsByFileReference(String fileReference);
    @Query(value = """
    SELECT * FROM bulk_import_jobs
    WHERE status = 'QUEUED'
       OR (status = 'RUNNING' AND lease_until <= :now)
    ORDER BY created_at, id
    LIMIT 1
    FOR UPDATE SKIP LOCKED
    """, nativeQuery = true)
    Optional<BulkImportJob> findNextClaimableForUpdate(
            @Param("now") Instant now
    );


}
