package com.stanislavsharov.dpp.passportdraft.domain;

import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.stanislavsharov.dpp.common.jsonschema.JsonObjects;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "passport_drafts", indexes = {
        @Index(name = "idx_passport_drafts_passport_updated", columnList = "passport_id, updated_at DESC"),
        @Index(name = "idx_passport_drafts_schema_version", columnList = "schema_version_id"),
        @Index(name = "idx_passport_drafts_passport_status", columnList = "passport_id, status")
})
public class PassportDraft {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "passport_id", nullable = false, updatable = false)
    private Passport passport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "schema_version_id", nullable = false, updatable = false)
    private PassportSchemaVersion schemaVersion;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> data;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DraftStatus status = DraftStatus.DRAFT;

    @Column(name = "validated_at")
    private Instant validatedAt;

    public void markValidated() {
        status = DraftStatus.VALIDATED;
        validatedAt = Instant.now();
    }

    public void markDraft() {
        status = DraftStatus.DRAFT;
        validatedAt = null;
    }

    public DraftStatus getStatus() { return status; }
    public Instant getValidatedAt() { return validatedAt; }

    protected PassportDraft() {}

    public PassportDraft(Passport passport, PassportSchemaVersion schemaVersion, String title, Map<String, Object> data) {
        this.passport = Objects.requireNonNull(passport, "passport cannot be null");
        this.schemaVersion = Objects.requireNonNull(schemaVersion, "schemaVersion cannot be null");
        rename(title);
        replaceData(data);
    }

    public void rename(String title) {
        if (title == null || title.trim().isBlank() || title.trim().length() > 120) {
            throw new IllegalArgumentException("title must contain between 1 and 120 characters");
        }
        this.title = title.trim();
    }

    public void replaceData(Map<String, Object> data) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null");
        }
        this.data = JsonObjects.copy(data);
        markDraft();
    }

    public UUID getId() { return id; }
    public Passport getPassport() { return passport; }
    public PassportSchemaVersion getSchemaVersion() { return schemaVersion; }
    public String getTitle() { return title; }
    public Map<String, Object> getData() {
        return JsonObjects.copy(data);
    }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
