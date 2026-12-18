package com.pharma.shipment;

import com.pharma.shipment.service.OutboxRelayService;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String SHIPMENT_ORDER_EVENTS_QUEUE = "shipment.order-events.queue";

    @Bean
    public TopicExchange pharmaEventsExchange() {
        return new TopicExchange(OutboxRelayService.EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue shipmentOrderEventsQueue() {
        return new Queue(SHIPMENT_ORDER_EVENTS_QUEUE, true);
    }

    @Bean
    public Binding bindOrderReserved(Queue shipmentOrderEventsQueue, TopicExchange pharmaEventsExchange) {
        return BindingBuilder.bind(shipmentOrderEventsQueue)
                .to(pharmaEventsExchange)
                .with("OrderReserved");
    }

    @Bean
    public Binding bindOrderCancelled(Queue shipmentOrderEventsQueue, TopicExchange pharmaEventsExchange) {
        return BindingBuilder.bind(shipmentOrderEventsQueue)
                .to(pharmaEventsExchange)
                .with("OrderCancelled");
    }
}