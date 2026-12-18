package com.pharma.inventory.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.pharma.inventory.domain.BatchReservation;
import com.pharma.inventory.domain.MedicineBatch;
import com.pharma.inventory.domain.OutboxEvent;
import com.pharma.inventory.domain.ProcessedEvent;
import com.pharma.inventory.repository.BatchReservationRepository;
import com.pharma.inventory.repository.MedicineBatchRepository;
import com.pharma.inventory.repository.OutboxEventRepository;
import com.pharma.inventory.repository.ProcessedEventRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BatchReservationService {

    public static final String CONSUMER_NAME = "inventory-order-events";

    private final MedicineBatchRepository batchRepo;
    private final BatchReservationRepository reservationRepo;
    private final OutboxEventRepository outboxRepo;
    private final ProcessedEventRepository processedRepo;
    private final ObjectMapper objectMapper;

    public BatchReservationService(
            MedicineBatchRepository batchRepo,
            BatchReservationRepository reservationRepo,
            OutboxEventRepository outboxRepo,
            ProcessedEventRepository processedRepo,
            ObjectMapper objectMapper) {
        this.batchRepo = batchRepo;
        this.reservationRepo = reservationRepo;
        this.outboxRepo = outboxRepo;
        this.processedRepo = processedRepo;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleOrderPlaced(JsonNode event) {
        UUID eventId = extractUuid(event, "eventId", UUID.randomUUID());
        if (processedRepo.existsById(eventId)) {
            return;
        }

        UUID orderId = extractRequiredUuid(event, "orderId");
        UUID medicineId = extractRequiredUuid(event, "medicineId");
        int quantity = event.path("quantity").asInt(0);
        UUID correlationId = extractUuid(event, "correlationId", orderId);

        processedRepo.save(new ProcessedEvent(eventId, CONSUMER_NAME));

        if (reservationRepo.existsByOrderId(orderId)) {
            return;
        }

        if (quantity <= 0) {
            recordFailure(orderId, correlationId, "Invalid order quantity");
            return;
        }

        List<MedicineBatch> candidates = batchRepo
                .findByMedicineIdAndExpiryDateGreaterThanEqualOrderByExpiryDateAsc(
                        medicineId, LocalDate.now());

        MedicineBatch selected = candidates.stream()
                .filter(b -> !b.isRecalled() && b.getAvailableQuantity() >= quantity)
                .findFirst()
                .orElse(null);

        if (selected == null) {
            recordFailure(orderId, correlationId, "Insufficient cold-chain stock");
            return;
        }

        selected.reserve(quantity);
        batchRepo.save(selected);

        UUID reservationId = UUID.randomUUID();
        reservationRepo.save(new BatchReservation(
                reservationId,
                orderId,
                selected.getId(),
                medicineId,
                quantity,
                "RESERVED"));

        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("eventType", "BatchReserved");
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("orderId", orderId.toString());
        payload.put("batchId", selected.getId().toString());
        payload.put("reservedQuantity", quantity);

        outboxRepo.save(new OutboxEvent(
                UUID.randomUUID(),
                "BatchReservation",
                orderId,
                "BatchReserved",
                correlationId,
                payload.toString()));
    }

    private void recordFailure(UUID orderId, UUID correlationId, String reason) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("eventType", "BatchReservationFailed");
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("orderId", orderId.toString());
        payload.put("reason", reason);

        outboxRepo.save(new OutboxEvent(
                UUID.randomUUID(),
                "BatchReservation",
                orderId,
                "BatchReservationFailed",
                correlationId,
                payload.toString()));
    }

    private UUID extractRequiredUuid(JsonNode node, String fieldName) {
        String raw = node.path(fieldName).asText(null);
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Missing required UUID field: " + fieldName);
        }
        return UUID.fromString(raw);
    }

    private UUID extractUuid(JsonNode node, String fieldName, UUID fallback) {
        String raw = node.path(fieldName).asText(null);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return UUID.fromString(raw);
    }
}