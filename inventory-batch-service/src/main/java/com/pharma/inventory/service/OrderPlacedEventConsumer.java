package com.pharma.inventory.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.inventory.config.RabbitMqConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OrderPlacedEventConsumer {

    private final BatchReservationService reservationService;
    private final ObjectMapper objectMapper;

    public OrderPlacedEventConsumer(BatchReservationService reservationService, ObjectMapper objectMapper) {
        this.reservationService = reservationService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMqConfig.INVENTORY_ORDER_EVENTS_QUEUE)
    public void onMessage(String rawPayload) throws Exception {
        JsonNode root = objectMapper.readTree(rawPayload);
        JsonNode payload = root.isTextual() ? objectMapper.readTree(root.asText()) : root;
        reservationService.handleOrderPlaced(payload);
    }
}
