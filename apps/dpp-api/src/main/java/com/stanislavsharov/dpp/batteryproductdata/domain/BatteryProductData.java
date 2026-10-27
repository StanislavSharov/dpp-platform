package com.stanislavsharov.dpp.batteryproductdata.domain;

import com.stanislavsharov.dpp.product.domain.Product;
import java.math.BigDecimal;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "battery_product_data")
public class BatteryProductData {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, unique = true)
    private Product product;

    @Column(name = "chemistry", nullable = false, length = 255)
    private String chemistry;

    @Column(name = "nominal_voltage", nullable = false, precision = 19, scale = 6)
    private BigDecimal nominalVoltage;

    @Column(name = "capacity_ah", nullable = false, precision = 19, scale = 6)
    private BigDecimal capacityAh;

    @Column(name = "energy_wh", nullable = false, precision = 19, scale = 6)
    private BigDecimal energyWh;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected BatteryProductData() {}

    public BatteryProductData(Product product, String chemistry, BigDecimal nominalVoltage,
                              BigDecimal capacityAh, BigDecimal energyWh) {
        this.product = Objects.requireNonNull(product, "product cannot be null");
        Objects.requireNonNull(chemistry, "chemistry cannot be null");
        if (chemistry.isBlank() || chemistry.length() > 255) {
            throw new IllegalArgumentException("chemistry must contain between 1 and 255 characters");
        }
        this.chemistry = chemistry;
        this.nominalVoltage = requirePositive(nominalVoltage, "nominalVoltage");
        this.capacityAh = requirePositive(capacityAh, "capacityAh");
        this.energyWh = requirePositive(energyWh, "energyWh");
    }
    private static BigDecimal requirePositive(
            BigDecimal value,
            String fieldName
    ) {
        Objects.requireNonNull(value, fieldName + " cannot be null");

        if (value.signum() <= 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be positive"
            );
        }

        return value;
    }

    public void updateDetails(String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
        if (chemistry == null || chemistry.isBlank() || chemistry.length() > 255) {
            throw new IllegalArgumentException("chemistry must contain between 1 and 255 characters");
        }
        if (nominalVoltage == null || nominalVoltage.signum() <= 0 || Math.max(nominalVoltage.scale(), 0) > 6
                || nominalVoltage.precision() - nominalVoltage.scale() > 13) {
            throw new IllegalArgumentException("nominalVoltage must be positive with at most 13 integer and 6 fractional digits");
        }
        if (capacityAh == null || capacityAh.signum() <= 0 || Math.max(capacityAh.scale(), 0) > 6
                || capacityAh.precision() - capacityAh.scale() > 13) {
            throw new IllegalArgumentException("capacityAh must be positive with at most 13 integer and 6 fractional digits");
        }
        if (energyWh == null || energyWh.signum() <= 0 || Math.max(energyWh.scale(), 0) > 6
                || energyWh.precision() - energyWh.scale() > 13) {
            throw new IllegalArgumentException("energyWh must be positive with at most 13 integer and 6 fractional digits");
        }
        this.chemistry = chemistry;
        this.nominalVoltage = nominalVoltage;
        this.capacityAh = capacityAh;
        this.energyWh = energyWh;
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getChemistry() {
        return chemistry;
    }

    public BigDecimal getNominalVoltage() {
        return nominalVoltage;
    }

    public BigDecimal getCapacityAh() {
        return capacityAh;
    }

    public BigDecimal getEnergyWh() {
        return energyWh;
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
