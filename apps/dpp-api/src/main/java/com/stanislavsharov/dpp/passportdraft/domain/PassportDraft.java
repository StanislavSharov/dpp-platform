package com.stanislavsharov.dpp.passportdraft.domain;

import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "passport_drafts", indexes = {
        @Index(name = "idx_passport_drafts_passport_updated", columnList = "passport_id, updated_at DESC"),
        @Index(name = "idx_passport_drafts_schema_version", columnList = "schema_version_id")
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
        this.data = copyObject(data, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static Map<String, Object> copyObject(Map<?, ?> source, Set<Object> ancestors) {
        if (!ancestors.add(source)) {
            throw new IllegalArgumentException("JSON cannot contain cyclic references");
        }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            source.forEach((key, value) -> {
                if (!(key instanceof String text)) {
                    throw new IllegalArgumentException("JSON object keys must be strings");
                }
                result.put(text, copyValue(value, ancestors));
            });
            return Collections.unmodifiableMap(result);
        } finally {
            ancestors.remove(source);
        }
    }

    private static Object copyValue(Object value, Set<Object> ancestors) {
        if (value instanceof Map<?, ?> map) return copyObject(map, ancestors);
        if (value instanceof List<?> list) {
            if (!ancestors.add(list)) throw new IllegalArgumentException("JSON cannot contain cyclic references");
            try {
                List<Object> result = new ArrayList<>();
                list.forEach(item -> result.add(copyValue(item, ancestors)));
                return Collections.unmodifiableList(result);
            } finally {
                ancestors.remove(list);
            }
        }
        if (value == null || value instanceof String || value instanceof Boolean
                || value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger || value instanceof BigDecimal
                || (value instanceof Double d && Double.isFinite(d))) return value;
        if (value instanceof Float f && Float.isFinite(f)) return Double.valueOf(f.toString());
        throw new IllegalArgumentException("data must contain only JSON objects, lists and scalar values");
    }

    public UUID getId() { return id; }
    public Passport getPassport() { return passport; }
    public PassportSchemaVersion getSchemaVersion() { return schemaVersion; }
    public String getTitle() { return title; }
    public Map<String, Object> getData() {
        return copyObject(data, Collections.newSetFromMap(new IdentityHashMap<>()));
    }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
