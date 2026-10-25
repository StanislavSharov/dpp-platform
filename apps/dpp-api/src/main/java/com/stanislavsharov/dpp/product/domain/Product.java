package com.stanislavsharov.dpp.product.domain;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "products",
        uniqueConstraints = @UniqueConstraint(name = "uq_products_organization_identifier",
                columnNames = {"organization_id", "identifier"}),
        indexes = {
                @Index(name = "idx_products_organization_category", columnList = "organization_id, category_id"),
                @Index(name = "idx_products_category_id", columnList = "category_id")
        })
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ProductCategory category;

    @Column(name = "identifier", nullable = false, length = 100)
    private String identifier;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Product() {}

    public Product(Organization organization, ProductCategory category,
                   String identifier, String name, String description) {
        this.organization = Objects.requireNonNull(organization, "organization cannot be null");
        this.category = Objects.requireNonNull(category, "category cannot be null");
        this.identifier = Objects.requireNonNull(identifier, "identifier cannot be null");
        this.name = Objects.requireNonNull(name, "name cannot be null");
        if (identifier.isBlank()) {
            throw new IllegalArgumentException("identifier cannot be blank");
        }
        if (name.isBlank()) {
            throw new IllegalArgumentException("name cannot be blank");
        }
        this.description = description;
    }

    public UUID getId() {
        return id;
    }

    public void updateDetails(String name, String description) {
        Objects.requireNonNull(name, "name cannot be null");
        if (name.isBlank() || name.length() > 255) {
            throw new IllegalArgumentException("name must contain between 1 and 255 characters");
        }
        this.name = name;
        this.description = description;
    }

    public Organization getOrganization() {
        return organization;
    }

    public ProductCategory getCategory() {
        return category;
    }

    public String getIdentifier() {
        return identifier;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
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
