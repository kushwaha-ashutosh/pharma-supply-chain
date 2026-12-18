package com.pharma.shipment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.shipment.RabbitMqConfig;
import java.util.UUID;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class OrderEventConsumer {

    private final ShipmentAuditService shipmentAuditService;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(ShipmentAuditService shipmentAuditService, ObjectMapper objectMapper) {
        this.shipmentAuditService = shipmentAuditService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMqConfig.SHIPMENT_ORDER_EVENTS_QUEUE)
    public void onOrderEvent(
            String rawPayload,
            @Header(name = "eventType", required = false) String eventTypeHeader,
            @Header(name = "messageId", required = false) String messageIdHeader,
            @Header(name = "X-Correlation-Id", required = false) String correlationIdHeader) throws Exception {

        JsonNode root = objectMapper.readTree(rawPayload);
        JsonNode payload = root.isTextual() ? objectMapper.readTree(root.asText()) : root;

        UUID eventId = resolveEventId(messageIdHeader, payload);
        UUID orderId = UUID.fromString(payload.path("orderId").asText());
        UUID correlationId = correlationIdHeader != null && !correlationIdHeader.isBlank()
                ? UUID.fromString(correlationIdHeader)
                : orderId;
        String eventType = eventTypeHeader != null && !eventTypeHeader.isBlank()
                ? eventTypeHeader
                : payload.path("eventType").asText();

        if ("OrderReserved".equals(eventType)) {
            UUID pharmacyId = parseUuidOrDefault(
                    payload.path("pharmacyId").asText(""),
                    UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"));
            UUID medicineId = parseUuidOrDefault(
                    payload.path("medicineId").asText(""),
                    UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"));
            int quantity = payload.path("quantity").asInt(0);
            shipmentAuditService.handleOrderReserved(
                    eventId, orderId, pharmacyId, medicineId, quantity, correlationId);
        } else if ("OrderCancelled".equals(eventType)) {
            String reason = payload.path("reason").asText(
                    payload.path("failureReason").asText("ORDER_CANCELLED"));
            shipmentAuditService.handleOrderCancelled(eventId, orderId, reason, correlationId);
        }
    }

    private UUID resolveEventId(String messageIdHeader, JsonNode payload) {
        if (messageIdHeader != null && !messageIdHeader.isBlank()) {
            return UUID.fromString(messageIdHeader);
        }
        String bodyEventId = payload.path("eventId").asText("");
        if (!bodyEventId.isBlank()) {
            return UUID.fromString(bodyEventId);
        }
        return UUID.randomUUID();
    }

    private UUID parseUuidOrDefault(String raw, UUID fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return UUID.fromString(raw);
    }
}