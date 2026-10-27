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
        apply(new BatterySpecifications(chemistry, nominalVoltage, capacityAh, energyWh));
    }

    public void updateDetails(String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
        apply(new BatterySpecifications(chemistry, nominalVoltage, capacityAh, energyWh));
    }

    private void apply(BatterySpecifications specifications) {
        this.chemistry = specifications.chemistry();
        this.nominalVoltage = specifications.nominalVoltage();
        this.capacityAh = specifications.capacityAh();
        this.energyWh = specifications.energyWh();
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
