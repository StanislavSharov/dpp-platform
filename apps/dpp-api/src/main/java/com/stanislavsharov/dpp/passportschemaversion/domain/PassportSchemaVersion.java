package com.stanislavsharov.dpp.passportschemaversion.domain;

import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "passport_schema_versions", uniqueConstraints =
        @UniqueConstraint(name = "uq_passport_schema_versions_schema_number", columnNames = {"schema_id", "version_number"}))
public class PassportSchemaVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "schema_id", nullable = false, updatable = false)
    private PassportSchema schema;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "schema_definition", nullable = false, columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> definition;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PassportSchemaVersion() {}

    public PassportSchemaVersion(PassportSchema schema, int versionNumber, Map<String, Object> definition) {
        this.schema = Objects.requireNonNull(schema, "schema cannot be null");
        if (versionNumber <= 0) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        this.versionNumber = versionNumber;
        this.definition = new LinkedHashMap<>(Objects.requireNonNull(definition, "definition cannot be null"));
    }

    public UUID getId() {
        return id;
    }

    public PassportSchema getSchema() {
        return schema;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public Map<String, Object> getDefinition() {
        return new LinkedHashMap<>(definition);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
