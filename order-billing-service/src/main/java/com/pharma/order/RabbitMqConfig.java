package com.pharma.order;

import com.pharma.order.service.OutboxRelayService;
import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String ORDER_BATCH_EVENTS_QUEUE = "order.batch-events.queue";
    public static final String ORDER_BATCH_EVENTS_DLQ = "order.batch-events.dlq";
    public static final String DEAD_LETTER_EXCHANGE = "pharma.events.dlx";

    @Bean
    public TopicExchange pharmaEventsExchange() {
        return new TopicExchange(OutboxRelayService.EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange pharmaDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue orderBatchEventsDlq() {
        return QueueBuilder.durable(ORDER_BATCH_EVENTS_DLQ).build();
    }

    @Bean
    public Binding bindOrderBatchEventsDlq(Queue orderBatchEventsDlq, DirectExchange pharmaDeadLetterExchange) {
        return BindingBuilder.bind(orderBatchEventsDlq)
                .to(pharmaDeadLetterExchange)
                .with(ORDER_BATCH_EVENTS_QUEUE);
    }

    @Bean
    public Queue orderBatchEventsQueue() {
        return QueueBuilder.durable(ORDER_BATCH_EVENTS_QUEUE)
                .withArguments(Map.of(
                        "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                        "x-dead-letter-routing-key", ORDER_BATCH_EVENTS_QUEUE
                ))
                .build();
    }

    @Bean
    public Binding bindBatchReserved(Queue orderBatchEventsQueue, TopicExchange pharmaEventsExchange) {
        return BindingBuilder.bind(orderBatchEventsQueue)
                .to(pharmaEventsExchange)
                .with("BatchReserved");
    }

    @Bean
    public Binding bindBatchReservationFailed(Queue orderBatchEventsQueue, TopicExchange pharmaEventsExchange) {
        return BindingBuilder.bind(orderBatchEventsQueue)
                .to(pharmaEventsExchange)
                .with("BatchReservationFailed");
    }
}