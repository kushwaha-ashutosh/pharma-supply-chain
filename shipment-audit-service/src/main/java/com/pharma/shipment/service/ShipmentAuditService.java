package com.pharma.shipment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.shipment.domain.AuditTrailEntry;
import com.pharma.shipment.domain.OutboxEvent;
import com.pharma.shipment.domain.ProcessedEvent;
import com.pharma.shipment.domain.ShipmentOrder;
import com.pharma.shipment.domain.ShipmentStatus;
import com.pharma.shipment.repository.AuditTrailEntryRepository;
import com.pharma.shipment.repository.OutboxEventRepository;
import com.pharma.shipment.repository.ProcessedEventRepository;
import com.pharma.shipment.repository.ShipmentOrderRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentAuditService {

    public static final String CONSUMER_NAME = "shipment-order-events";

    private final ShipmentOrderRepository shipmentOrderRepository;
    private final AuditTrailEntryRepository auditTrailEntryRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    public ShipmentAuditService(
            ShipmentOrderRepository shipmentOrderRepository,
            AuditTrailEntryRepository auditTrailEntryRepository,
            OutboxEventRepository outboxEventRepository,
            ProcessedEventRepository processedEventRepository,
            ObjectMapper objectMapper) {
        this.shipmentOrderRepository = shipmentOrderRepository;
        this.auditTrailEntryRepository = auditTrailEntryRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.processedEventRepository = processedEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleOrderReserved(
            UUID eventId,
            UUID orderId,
            UUID pharmacyId,
            UUID medicineId,
            Integer quantity,
            UUID correlationId) {

        if (processedEventRepository.existsById(eventId)) {
            return;
        }

        UUID shipmentId = shipmentOrderRepository.findByOrderId(orderId)
                .map(ShipmentOrder::getId)
                .orElseGet(() -> {
                    ShipmentOrder created = new ShipmentOrder(
                            UUID.randomUUID(),
                            orderId,
                            pharmacyId,
                            medicineId,
                            quantity,
                            Boolean.TRUE,
                            ShipmentStatus.SCHEDULED);
                    return shipmentOrderRepository.save(created).getId();
                });

        AuditTrailEntry audit = new AuditTrailEntry(
                UUID.randomUUID(),
                orderId,
                eventId,
                correlationId,
                "OrderReserved",
                "SHIPMENT_SCHEDULED",
                "Scheduled cold-chain shipment " + shipmentId + " for quantity " + quantity);
        auditTrailEntryRepository.save(audit);

        Map<String, Object> eventPayload = new LinkedHashMap<>();
        eventPayload.put("eventId", UUID.randomUUID().toString());
        eventPayload.put("eventType", "ShipmentScheduled");
        eventPayload.put("shipmentId", shipmentId.toString());
        eventPayload.put("orderId", orderId.toString());
        eventPayload.put("medicineId", medicineId.toString());
        eventPayload.put("quantity", quantity);
        eventPayload.put("correlationId", correlationId.toString());

        OutboxEvent outboxEvent = new OutboxEvent(
                UUID.randomUUID(),
                "ShipmentOrder",
                orderId,
                "ShipmentScheduled",
                correlationId,
                toJson(eventPayload));
        outboxEventRepository.save(outboxEvent);

        processedEventRepository.save(new ProcessedEvent(eventId, CONSUMER_NAME));
    }

    @Transactional
    public void handleOrderCancelled(
            UUID eventId,
            UUID orderId,
            String reason,
            UUID correlationId) {

        if (processedEventRepository.existsById(eventId)) {
            return;
        }

        shipmentOrderRepository.findByOrderId(orderId).ifPresent(ShipmentOrder::markCancelledNoShipment);

        AuditTrailEntry audit = new AuditTrailEntry(
                UUID.randomUUID(),
                orderId,
                eventId,
                correlationId,
                "OrderCancelled",
                "ORDER_CANCELLED_AUDIT",
                "Recorded cancelled order audit: " + reason);
        auditTrailEntryRepository.save(audit);

        processedEventRepository.save(new ProcessedEvent(eventId, CONSUMER_NAME));
    }

    private String toJson(Map<String, Object> data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize shipment outbox payload", ex);
        }
    }
}