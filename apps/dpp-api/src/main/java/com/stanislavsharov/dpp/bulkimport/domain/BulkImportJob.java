package com.stanislavsharov.dpp.bulkimport.domain;

import com.stanislavsharov.dpp.organization.domain.Organization;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "bulk_import_jobs")
public class BulkImportJob {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "category_id", nullable = false, updatable = false)
    private UUID categoryId;

    @Column(name = "schema_version_id", nullable = false, updatable = false)
    private UUID schemaVersionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "mapping", nullable = false, columnDefinition = "jsonb", updatable = false)
    private Map<String, String> mapping;

    @Column(name = "file_reference", nullable = false, updatable = false)
    private String fileReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private BulkImportStatus status = BulkImportStatus.QUEUED;

    @Column(name = "total_rows")
    private Integer totalRows;

    @Column(name = "processed_rows", nullable = false)
    private int processedRows;

    @Column(name = "error_code")
    private String errorCode;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public UUID getId() {
        return id;
    }

    public Organization getOrganization() {
        return organization;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public UUID getSchemaVersionId() {
        return schemaVersionId;
    }

    public Map<String, String> getMapping() {
        return mapping == null ? null : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(mapping));
    }

    public String getFileReference() {
        return fileReference;
    }

    public BulkImportStatus getStatus() {
        return status;
    }

    public Integer getTotalRows() {
        return totalRows;
    }

    public int getProcessedRows() {
        return processedRows;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getLeaseUntil() {
        return leaseUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public long getVersion() {
        return version;
    }
}


