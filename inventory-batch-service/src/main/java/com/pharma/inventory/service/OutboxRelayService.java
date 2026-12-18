package com.pharma.inventory.service;

import com.pharma.inventory.config.RabbitMqConfig;
import com.pharma.inventory.domain.OutboxEvent;
import com.pharma.inventory.repository.OutboxEventRepository;
import java.util.List;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxRelayService {

    private final OutboxEventRepository outboxRepo;
    private final RabbitTemplate rabbitTemplate;
    private final int maxRetries;

    public OutboxRelayService(
            OutboxEventRepository outboxRepo,
            RabbitTemplate rabbitTemplate,
            @Value("${app.outbox.max-retries:5}") int maxRetries) {
        this.outboxRepo = outboxRepo;
        this.rabbitTemplate = rabbitTemplate;
        this.maxRetries = Math.max(1, maxRetries);
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> batch = outboxRepo.findTop50ByStatusOrderByCreatedAtAsc("NEW");
        for (OutboxEvent event : batch) {
            try {
                rabbitTemplate.convertAndSend(
                        RabbitMqConfig.EXCHANGE_NAME,
                        event.getEventType(),
                        event.getPayload(),
                        msg -> {
                            msg.getMessageProperties().setMessageId(event.getId().toString());
                            msg.getMessageProperties().setHeader("X-Correlation-Id", event.getCorrelationId().toString());
                            msg.getMessageProperties().setHeader("eventType", event.getEventType());
                            return msg;
                        });
                event.markPublished();
            } catch (Exception ex) {
                event.incrementRetry();
                if (event.getRetryCount() >= maxRetries) {
                    event.markFailed();
                }
            }
        }
    }
}