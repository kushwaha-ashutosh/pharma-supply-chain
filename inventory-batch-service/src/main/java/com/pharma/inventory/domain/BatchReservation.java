package com.pharma.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "batch_reservations")
public class BatchReservation {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BatchReservation() {
    }

    public BatchReservation(
            UUID id,
            UUID orderId,
            UUID batchId,
            UUID medicineId,
            int reservedQuantity,
            String status) {
        this.id = id;
        this.orderId = orderId;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.reservedQuantity = reservedQuantity;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public String getStatus() {
        return status;
    }
}
