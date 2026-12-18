package com.pharma.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.order.RabbitMqConfig;
import java.util.UUID;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class BatchEventConsumer {

    private final OrderSagaService orderSagaService;
    private final ObjectMapper objectMapper;

    public BatchEventConsumer(OrderSagaService orderSagaService, ObjectMapper objectMapper) {
        this.orderSagaService = orderSagaService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMqConfig.ORDER_BATCH_EVENTS_QUEUE)
    public void onBatchEvent(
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

        if ("BatchReserved".equals(eventType)) {
            orderSagaService.handleBatchReserved(eventId, orderId, correlationId);
        } else if ("BatchReservationFailed".equals(eventType)) {
            String reason = payload.path("reason").asText("BATCH_RESERVATION_FAILED");
            orderSagaService.handleBatchReservationFailed(eventId, orderId, reason, correlationId);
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
}