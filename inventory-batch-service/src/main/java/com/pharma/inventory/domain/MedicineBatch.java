package com.pharma.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "medicine_batches")
public class MedicineBatch {

    @Id
    private UUID id;

    @Column(name = "batch_number", nullable = false, unique = true, length = 40)
    private String batchNumber;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Column(name = "cold_chain_required", nullable = false)
    private boolean coldChainRequired;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(nullable = false)
    private boolean recalled;

    @Column(name = "recall_reason", length = 200)
    private String recallReason;

    @Column(name = "recalled_at")
    private Instant recalledAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MedicineBatch() {
    }

    public MedicineBatch(
            UUID id,
            String batchNumber,
            UUID medicineId,
            int availableQuantity,
            int reservedQuantity,
            boolean coldChainRequired,
            LocalDate expiryDate) {
        this.id = id;
        this.batchNumber = batchNumber;
        this.medicineId = medicineId;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = reservedQuantity;
        this.coldChainRequired = coldChainRequired;
        this.expiryDate = expiryDate;
        this.recalled = false;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public boolean isColdChainRequired() {
        return coldChainRequired;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public boolean isRecalled() {
        return recalled;
    }

    public String getRecallReason() {
        return recallReason;
    }

    public Instant getRecalledAt() {
        return recalledAt;
    }

    public void reserve(int quantity) {
        if (this.recalled) {
            throw new IllegalStateException("Cannot reserve stock from recalled batch " + this.batchNumber);
        }
        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
        this.updatedAt = Instant.now();
    }

    public void quarantineAndRecall(String reason) {
        this.recalled = true;
        this.recallReason = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Quality / cold-chain excursion recall";
        this.recalledAt = Instant.now();
        this.availableQuantity = 0;
        this.updatedAt = this.recalledAt;
    }
}