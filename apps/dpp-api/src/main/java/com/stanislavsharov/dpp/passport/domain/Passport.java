package com.stanislavsharov.dpp.passport.domain;

import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.common.jsonschema.JsonObjects;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.Map;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "passports", uniqueConstraints =
        @UniqueConstraint(name = "uq_passports_product", columnNames = "product_id"),
        indexes = @Index(name = "idx_passports_published_schema_version", columnList = "published_schema_version_id"))
public class Passport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PassportStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "published_data", columnDefinition = "jsonb")
    private Map<String, Object> publishedData;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "published_schema_version_id")
    private PassportSchemaVersion publishedSchemaVersion;

    @Column(name = "published_at")
    private Instant publishedAt;

    public void refreshDraftStatus(boolean hasValidatedDrafts) {
        if (publishedData != null) {
            status = PassportStatus.PUBLISHED;
        } else {
            status = hasValidatedDrafts ? PassportStatus.VALIDATED : PassportStatus.DRAFT;
        }
    }

    /** Called only by the authorized, transactional draft publishing workflow after validation. */
    public void publish(Map<String, Object> data, PassportSchemaVersion schemaVersion) {
        Map<String, Object> copy = JsonObjects.copy(data);
        Objects.requireNonNull(schemaVersion, "schemaVersion cannot be null");
        publishedData = copy;
        publishedSchemaVersion = schemaVersion;
        publishedAt = Instant.now();
        status = PassportStatus.PUBLISHED;
    }

    public boolean hasPublishedData() { return publishedData != null; }
    public Map<String, Object> getPublishedData() {
        return publishedData == null ? null : JsonObjects.copy(publishedData);
    }
    public PassportSchemaVersion getPublishedSchemaVersion() { return publishedSchemaVersion; }
    public Instant getPublishedAt() { return publishedAt; }

    protected Passport() {}

    public Passport(Product product) {
        this.product = Objects.requireNonNull(product, "product cannot be null");
        this.status = PassportStatus.DRAFT;
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public PassportStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
