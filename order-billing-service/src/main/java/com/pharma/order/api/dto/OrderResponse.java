package com.pharma.order.api.dto;

import com.pharma.order.domain.OrderStatus;
import com.pharma.order.domain.PurchaseOrder;
import java.math.BigDecimal;
import java.util.UUID;

public record OrderResponse(
        UUID orderId,
        String orderNumber,
        UUID pharmacyId,
        UUID medicineId,
        int quantity,
        BigDecimal totalAmount,
        BigDecimal creditHoldAmount,
        OrderStatus status,
        String failureReason
) {
    public static OrderResponse from(PurchaseOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getPharmacyId(),
                order.getMedicineId(),
                order.getQuantity(),
                order.getTotalAmount(),
                order.getCreditHoldAmount(),
                order.getStatus(),
                order.getFailureReason()
        );
    }
}