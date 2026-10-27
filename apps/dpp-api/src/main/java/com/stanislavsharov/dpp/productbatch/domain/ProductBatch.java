package com.stanislavsharov.dpp.productbatch.domain;

import com.stanislavsharov.dpp.product.domain.Product;
import java.time.LocalDate;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "product_batches", uniqueConstraints = {
        @UniqueConstraint(name = "uq_product_batches_product_number", columnNames = {"product_id", "batch_number"}),
        @UniqueConstraint(name = "uq_product_batches_id_product", columnNames = {"id", "product_id"})
})
public class ProductBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "batch_number", nullable = false, length = 255)
    private String batchNumber;

    @Column(name = "manufactured_at")
    private LocalDate manufacturedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ProductBatch() {}

    public ProductBatch(Product product, String batchNumber, LocalDate manufacturedAt) {
        this.product = Objects.requireNonNull(product, "product cannot be null");
        Objects.requireNonNull(batchNumber, "batchNumber cannot be null");
        if (batchNumber.isBlank() || batchNumber.length() > 255) {
            throw new IllegalArgumentException("batchNumber must contain between 1 and 255 characters");
        }
        this.batchNumber = batchNumber;
        this.manufacturedAt = manufacturedAt;
    }

    public void updateDetails(String batchNumber, LocalDate manufacturedAt) {
        if (batchNumber == null || batchNumber.isBlank() || batchNumber.length() > 255) {
            throw new IllegalArgumentException("batchNumber must contain between 1 and 255 characters");
        }
        this.batchNumber = batchNumber;
        this.manufacturedAt = manufacturedAt;
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public LocalDate getManufacturedAt() {
        return manufacturedAt;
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
