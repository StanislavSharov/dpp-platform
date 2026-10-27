package com.stanislavsharov.dpp.passportversion.domain;

import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.*;

@Entity
@Immutable
@Table(name = "passport_versions", uniqueConstraints =
        @UniqueConstraint(name = "uq_passport_versions_passport_number",
                columnNames = {"passport_id", "version_number"}))
public class PassportVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "passport_id", nullable = false, updatable = false)
    private Passport passport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "schema_version_id", nullable = false, updatable = false)
    private PassportSchemaVersion schemaVersion;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data", nullable = false, columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> data;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PassportVersion() {}

    public PassportVersion(Passport passport, PassportSchemaVersion schemaVersion,
                           int versionNumber, Map<String, Object> data) {
        this.passport = Objects.requireNonNull(passport, "passport cannot be null");
        this.schemaVersion = Objects.requireNonNull(schemaVersion, "schemaVersion cannot be null");
        if (versionNumber <= 0) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        this.versionNumber = versionNumber;
        this.data = copyObject(Objects.requireNonNull(data, "data cannot be null"));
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
                || (value instanceof Double number && Double.isFinite(number))
                || (value instanceof Float number && Float.isFinite(number))) {
            return value;
        }
        throw new IllegalArgumentException("data must contain only JSON objects, lists and scalar values");
    }

    public UUID getId() {
        return id;
    }

    public Passport getPassport() {
        return passport;
    }

    public PassportSchemaVersion getSchemaVersion() {
        return schemaVersion;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public Map<String, Object> getData() {
        return copyObject(data);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
