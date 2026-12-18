package com.pharma.order.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.order.domain.*;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.pharma.order.repository.*;

@Service
public class OrderSagaService {

    private static final String CONSUMER_NAME = "order-billing-batch-events";

    private final PurchaseOrderRepository orderRepo;
    private final PharmacyAccountRepository pharmacyRepo;
    private final OutboxEventRepository outboxRepo;
    private final ProcessedEventRepository processedRepo;
    private final ObjectMapper objectMapper;

    public OrderSagaService(PurchaseOrderRepository orderRepo,
                            PharmacyAccountRepository pharmacyRepo,
                            OutboxEventRepository outboxRepo,
                            ProcessedEventRepository processedRepo,
                            ObjectMapper objectMapper) {
        this.orderRepo = orderRepo;
        this.pharmacyRepo = pharmacyRepo;
        this.outboxRepo = outboxRepo;
        this.processedRepo = processedRepo;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PurchaseOrder createOrder(UUID pharmacyId, UUID medicineId,
                                     int quantity, BigDecimal unitPrice, UUID correlationId) {
        PharmacyAccount pharmacy = pharmacyRepo.findById(pharmacyId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown pharmacyId: " + pharmacyId));

        UUID orderId = UUID.randomUUID();
        String orderNumber = "PO-" + orderId.toString().substring(0, 8).toUpperCase();

        PurchaseOrder order = new PurchaseOrder(
                orderId, orderNumber, pharmacyId, medicineId, quantity, unitPrice);

        try {
            pharmacy.placeCreditHold(order.getCreditHoldAmount());
        } catch (IllegalStateException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }

        pharmacyRepo.save(pharmacy);
        orderRepo.save(order);

        Map<String, Object> placedPayload = new LinkedHashMap<>();
        placedPayload.put("orderId", orderId);
        placedPayload.put("orderNumber", orderNumber);
        placedPayload.put("pharmacyId", pharmacyId);
        placedPayload.put("medicineId", medicineId);
        placedPayload.put("quantity", quantity);

        outboxRepo.save(new OutboxEvent(
                UUID.randomUUID(),
                "PURCHASE_ORDER",
                orderId,
                "OrderPlaced",
                correlationId,
                toJson(placedPayload)
        ));

        return order;
    }

    @Transactional
    public void handleBatchReserved(UUID eventId, UUID orderId, UUID correlationId) {
        if (processedRepo.existsById(eventId)) {
            return;
        }
        orderRepo.findById(orderId).ifPresent(order -> {
            if (order.getStatus() == OrderStatus.PENDING_RESERVATION) {
                order.markReserved();

                Map<String, Object> reservedPayload = new LinkedHashMap<>();
                reservedPayload.put("orderId", order.getId());
                reservedPayload.put("orderNumber", order.getOrderNumber());
                reservedPayload.put("pharmacyId", order.getPharmacyId());
                reservedPayload.put("medicineId", order.getMedicineId());
                reservedPayload.put("quantity", order.getQuantity());
                reservedPayload.put("creditHoldAmount", order.getCreditHoldAmount());
                reservedPayload.put("status", "RESERVED");

                outboxRepo.save(new OutboxEvent(
                        UUID.randomUUID(),
                        "PURCHASE_ORDER",
                        orderId,
                        "OrderReserved",
                        correlationId,
                        toJson(reservedPayload)
                ));
            }
        });
        processedRepo.save(new ProcessedEvent(eventId, CONSUMER_NAME));
    }

    @Transactional
    public void handleBatchReservationFailed(UUID eventId, UUID orderId,
                                             String reason, UUID correlationId) {
        if (processedRepo.existsById(eventId)) {
            return;
        }
        orderRepo.findById(orderId).ifPresent(order -> {
            BigDecimal heldAmount = order.getCreditHoldAmount();
            order.cancelAndReleaseCredit(reason);
            pharmacyRepo.findById(order.getPharmacyId()).ifPresent(pharmacy -> {
                pharmacy.releaseCreditHold(heldAmount);
                pharmacyRepo.save(pharmacy);
            });

            Map<String, Object> cancelledPayload = new LinkedHashMap<>();
            cancelledPayload.put("orderId", order.getId());
            cancelledPayload.put("orderNumber", order.getOrderNumber());
            cancelledPayload.put("pharmacyId", order.getPharmacyId());
            cancelledPayload.put("medicineId", order.getMedicineId());
            cancelledPayload.put("quantity", order.getQuantity());
            cancelledPayload.put("reason", reason);

            outboxRepo.save(new OutboxEvent(
                    UUID.randomUUID(),
                    "PURCHASE_ORDER",
                    orderId,
                    "OrderCancelled",
                    correlationId,
                    toJson(cancelledPayload)
            ));
        });
        processedRepo.save(new ProcessedEvent(eventId, CONSUMER_NAME));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}