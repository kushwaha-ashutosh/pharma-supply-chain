package com.pharma.order.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder {

    @Id
    private UUID id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(name = "pharmacy_id", nullable = false)
    private UUID pharmacyId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "credit_hold_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal creditHoldAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(name = "failure_reason", length = 120)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PurchaseOrder() {}

    public PurchaseOrder(UUID id, String orderNumber, UUID pharmacyId, UUID medicineId,
                         int quantity, BigDecimal unitPrice) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.pharmacyId = pharmacyId;
        this.medicineId = medicineId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalAmount = unitPrice.multiply(BigDecimal.valueOf(quantity));
        this.creditHoldAmount = this.totalAmount;
        this.status = OrderStatus.PENDING_RESERVATION;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void markReserved() {
        this.status = OrderStatus.RESERVED;
        this.updatedAt = Instant.now();
    }

    public void cancelAndReleaseCredit(String reason) {
        if (this.status != OrderStatus.CANCELLED) {
            this.status = OrderStatus.CANCELLED;
            this.creditHoldAmount = BigDecimal.ZERO;
            this.failureReason = reason;
            this.updatedAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public UUID getPharmacyId() { return pharmacyId; }
    public UUID getMedicineId() { return medicineId; }
    public int getQuantity() { return quantity; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getCreditHoldAmount() { return creditHoldAmount; }
    public OrderStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
}