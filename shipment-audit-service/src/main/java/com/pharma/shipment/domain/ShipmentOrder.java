package com.pharma.shipment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "shipment_orders")
public class ShipmentOrder {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "pharmacy_id", nullable = false)
    private UUID pharmacyId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "cold_chain_required", nullable = false)
    private Boolean coldChainRequired;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ShipmentStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ShipmentOrder() {
    }

    public ShipmentOrder(
            UUID id,
            UUID orderId,
            UUID pharmacyId,
            UUID medicineId,
            Integer quantity,
            Boolean coldChainRequired,
            ShipmentStatus status) {
        this.id = id;
        this.orderId = orderId;
        this.pharmacyId = pharmacyId;
        this.medicineId = medicineId;
        this.quantity = quantity;
        this.coldChainRequired = coldChainRequired;
        this.status = status;
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markCancelledNoShipment() {
        this.status = ShipmentStatus.CANCELLED_NO_SHIPMENT;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getPharmacyId() {
        return pharmacyId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Boolean getColdChainRequired() {
        return coldChainRequired;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}