package com.stanislavsharov.dpp.passportschema.domain;

import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "passport_schemas", uniqueConstraints =
        @UniqueConstraint(name = "uq_passport_schemas_category_code", columnNames = {"category_id", "code"}))
public class PassportSchema {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false, updatable = false)
    private ProductCategory category;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PassportSchema() {}

    public PassportSchema(ProductCategory category, String code, String name) {
        this.category = Objects.requireNonNull(category, "category cannot be null");
        Objects.requireNonNull(code, "code cannot be null");
        Objects.requireNonNull(name, "name cannot be null");
        if (code.isBlank() || code.length() > 50) {
            throw new IllegalArgumentException("code must contain between 1 and 50 characters");
        }
        if (name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("name must contain between 1 and 100 characters");
        }
        this.code = code;
        this.name = name;
    }

    public void updateName(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        if (name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("name must contain between 1 and 100 characters");
        }
        this.name = name;
    }

    public UUID getId() {
        return id;
    }

    public ProductCategory getCategory() {
        return category;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
