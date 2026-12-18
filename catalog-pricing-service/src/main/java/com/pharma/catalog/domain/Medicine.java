package com.pharma.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicines")
public class Medicine {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "sku", nullable = false, unique = true, length = 64)
    private String sku;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "dosage_form", nullable = false, length = 64)
    private String dosageForm;

    @Column(name = "cold_chain_required", nullable = false)
    private Boolean coldChainRequired;

    @Column(name = "min_temp_celsius", precision = 4, scale = 1)
    private BigDecimal minTempCelsius;

    @Column(name = "max_temp_celsius", precision = 4, scale = 1)
    private BigDecimal maxTempCelsius;

    @Column(name = "base_unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseUnitPrice;

    @Column(name = "bulk_discount_threshold", nullable = false)
    private Integer bulkDiscountThreshold;

    @Column(name = "bulk_unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal bulkUnitPrice;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Medicine() {
    }

    public Medicine(
            UUID id,
            String sku,
            String name,
            String dosageForm,
            boolean coldChainRequired,
            BigDecimal minTempCelsius,
            BigDecimal maxTempCelsius,
            BigDecimal baseUnitPrice,
            int bulkDiscountThreshold,
            BigDecimal bulkUnitPrice) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.dosageForm = dosageForm;
        this.coldChainRequired = coldChainRequired;
        this.minTempCelsius = minTempCelsius;
        this.maxTempCelsius = maxTempCelsius;
        this.baseUnitPrice = baseUnitPrice;
        this.bulkDiscountThreshold = bulkDiscountThreshold;
        this.bulkUnitPrice = bulkUnitPrice;
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updatePricing(BigDecimal baseUnitPrice, int bulkDiscountThreshold, BigDecimal bulkUnitPrice) {
        this.baseUnitPrice = baseUnitPrice;
        this.bulkDiscountThreshold = bulkDiscountThreshold;
        this.bulkUnitPrice = bulkUnitPrice;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getDosageForm() {
        return dosageForm;
    }

    public Boolean getColdChainRequired() {
        return coldChainRequired;
    }

    public BigDecimal getMinTempCelsius() {
        return minTempCelsius;
    }

    public BigDecimal getMaxTempCelsius() {
        return maxTempCelsius;
    }

    public BigDecimal getBaseUnitPrice() {
        return baseUnitPrice;
    }

    public Integer getBulkDiscountThreshold() {
        return bulkDiscountThreshold;
    }

    public BigDecimal getBulkUnitPrice() {
        return bulkUnitPrice;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}