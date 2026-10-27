package com.stanislavsharov.dpp.passportschemaversion.domain;

import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Entity
@Immutable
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
        this.definition = copyObject(Objects.requireNonNull(definition, "definition cannot be null"));
    }

    private static Map<String, Object> copyObject(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            if (!(key instanceof String text)) {
                throw new IllegalArgumentException("JSON object keys must be strings");
            }
            copy.put(text, copyValue(value));
        });
        return Collections.unmodifiableMap(copy);
    }

    private static Object copyValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return copyObject(map);
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            list.forEach(element -> copy.add(copyValue(element)));
            return Collections.unmodifiableList(copy);
        }
        if (value == null || value instanceof String || value instanceof Boolean
                || value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger || value instanceof BigDecimal
                || (value instanceof Double number && Double.isFinite(number))) {
            return value;
        }
        throw new IllegalArgumentException("definition must contain only JSON objects, lists and scalar values");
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
        return copyObject(definition);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
