package com.pharma.shipment.service;

import com.pharma.shipment.domain.OutboxEvent;
import com.pharma.shipment.repository.OutboxEventRepository;
import java.util.List;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxRelayService {

    public static final String EXCHANGE_NAME = "pharma.events.exchange";

    private final OutboxEventRepository outboxRepo;
    private final RabbitTemplate rabbitTemplate;

    public OutboxRelayService(OutboxEventRepository outboxRepo, RabbitTemplate rabbitTemplate) {
        this.outboxRepo = outboxRepo;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> batch = outboxRepo.findTop50ByStatusOrderByCreatedAtAsc("NEW");
        for (OutboxEvent event : batch) {
            try {
                rabbitTemplate.convertAndSend(EXCHANGE_NAME, event.getEventType(), event.getPayload(), msg -> {
                    msg.getMessageProperties().setMessageId(event.getId().toString());
                    msg.getMessageProperties().setHeader("X-Correlation-Id", event.getCorrelationId().toString());
                    msg.getMessageProperties().setHeader("eventType", event.getEventType());
                    return msg;
                });
                event.markPublished();
            } catch (Exception ex) {
                event.incrementRetry();
            }
        }
    }
}