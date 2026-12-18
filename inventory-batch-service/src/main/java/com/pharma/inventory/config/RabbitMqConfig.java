package com.pharma.inventory.config;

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

    public static final String EXCHANGE_NAME = "pharma.events.exchange";
    public static final String INVENTORY_ORDER_EVENTS_QUEUE = "inventory.order-events.queue";
    public static final String INVENTORY_ORDER_EVENTS_DLQ = "inventory.order-events.dlq";
    public static final String DEAD_LETTER_EXCHANGE = "pharma.events.dlx";

    @Bean
    public TopicExchange pharmaEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange pharmaDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue inventoryOrderEventsDlq() {
        return QueueBuilder.durable(INVENTORY_ORDER_EVENTS_DLQ).build();
    }

    @Bean
    public Binding bindInventoryOrderEventsDlq(Queue inventoryOrderEventsDlq, DirectExchange pharmaDeadLetterExchange) {
        return BindingBuilder.bind(inventoryOrderEventsDlq)
                .to(pharmaDeadLetterExchange)
                .with(INVENTORY_ORDER_EVENTS_QUEUE);
    }

    @Bean
    public Queue inventoryOrderEventsQueue() {
        return QueueBuilder.durable(INVENTORY_ORDER_EVENTS_QUEUE)
                .withArguments(Map.of(
                        "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                        "x-dead-letter-routing-key", INVENTORY_ORDER_EVENTS_QUEUE
                ))
                .build();
    }

    @Bean
    public Binding bindOrderPlaced(Queue inventoryOrderEventsQueue, TopicExchange pharmaEventsExchange) {
        return BindingBuilder.bind(inventoryOrderEventsQueue)
                .to(pharmaEventsExchange)
                .with("OrderPlaced");
    }
}