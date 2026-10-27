package com.stanislavsharov.dpp.productitem.domain;

import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.product.domain.Product;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "product_items", uniqueConstraints =
        @UniqueConstraint(name = "uq_product_items_product_serial", columnNames = {"product_id", "serial_number"}))
public class ProductItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private ProductBatch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "serial_number", nullable = false, length = 255)
    private String serialNumber;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ProductItem() {}

    public ProductItem(ProductBatch batch, String serialNumber) {
        this.batch = Objects.requireNonNull(batch, "batch cannot be null");
        this.product = Objects.requireNonNull(batch.getProduct(), "batch product cannot be null");
        Objects.requireNonNull(serialNumber, "serialNumber cannot be null");
        if (serialNumber.isBlank() || serialNumber.length() > 255) {
            throw new IllegalArgumentException("serialNumber must contain between 1 and 255 characters");
        }
        this.serialNumber = serialNumber;
    }

    /** Only called by the audited correction operation. */
    public void correctSerialNumber(String serialNumber) {
        if (serialNumber == null || serialNumber.isBlank() || serialNumber.length() > 255) {
            throw new IllegalArgumentException("serialNumber must contain between 1 and 255 characters");
        }
        this.serialNumber = serialNumber;
    }

    public UUID getId() {
        return id;
    }

    public ProductBatch getBatch() {
        return batch;
    }

    public Product getProduct() {
        return product;
    }

    public String getSerialNumber() {
        return serialNumber;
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
