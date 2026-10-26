package com.stanislavsharov.dpp.product_category.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "product_categories")
public class ProductCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProductCategory() {}

    public ProductCategory(String code, String name) {
        validateDetails(name, code);
        this.code = code;
        this.name = name;
    }

    public void updateDetails(String name, String code, boolean active) {
        validateDetails(name, code);
        this.name = name;
        this.code = code;
        this.active = active;
    }

    private static void validateDetails(String name, String code) {
        Objects.requireNonNull(name, "name cannot be null");
        Objects.requireNonNull(code, "code cannot be null");
        if (name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("name must contain between 1 and 100 characters");
        }
        if (code.isBlank() || code.length() > 50) {
            throw new IllegalArgumentException("code must contain between 1 and 50 characters");
        }
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
