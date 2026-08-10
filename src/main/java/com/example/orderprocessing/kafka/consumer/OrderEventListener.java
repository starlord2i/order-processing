package com.example.orderprocessing.kafka.consumer;

import com.example.orderprocessing.config.KafkaTopicProperties;
import com.example.orderprocessing.domain.event.OrderEvent;
import com.example.orderprocessing.domain.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumes order events from {@code order-events}.
 * Unhandled exceptions are retried by {@link org.springframework.kafka.listener.DefaultErrorHandler}
 * and permanently failed records are routed to the DLQ topic.
 */
@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    /**
     * Sentinel value used in tests / demos to force a processing failure that
     * exercises the DLQ path. Production payloads should never use this item name.
     */
    static final String FORCE_FAILURE_ITEM = "FORCE_DLQ";

    private final KafkaTopicProperties topicProperties;

    public OrderEventListener(KafkaTopicProperties topicProperties) {
        this.topicProperties = topicProperties;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.order-events}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory")
    public void onOrderEvent(
            @Payload OrderEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        MDC.put("orderId", event.getOrderId());
        try {
            log.info(
                    "Consumed order event from topic='{}' partition={} offset={}: {}",
                    topic,
                    partition,
                    offset,
                    event);

            processEvent(event);

            log.info(
                    "Successfully processed order event for orderId={} (status → {})",
                    event.getOrderId(),
                    OrderStatus.PROCESSED);
        } finally {
            MDC.remove("orderId");
        }
    }

    /**
     * Business processing for a consumed order event.
     * Throws on unrecoverable errors so the error handler can route to DLQ.
     */
    void processEvent(OrderEvent event) {
        if (event.getOrderId() == null || event.getOrderId().isBlank()) {
            throw new IllegalArgumentException("Order event is missing required orderId");
        }

        // Demo hook: force an unhandled failure to verify DLQ routing
        if (FORCE_FAILURE_ITEM.equals(event.getItem())) {
            log.error(
                    "Force-failure item detected for orderId={} – throwing to exercise DLQ ('{}')",
                    event.getOrderId(),
                    topicProperties.getOrderEventsDlq());
            throw new IllegalStateException(
                    "Forced processing failure for DLQ demonstration, orderId=" + event.getOrderId());
        }

        log.debug(
                "Applying post-acceptance processing for orderId={}, customerId={}, amount={}",
                event.getOrderId(),
                event.getCustomerId(),
                event.getAmount());

        // Placeholder for fulfillment / notification / analytics side-effects
        log.info(
                "Order {} marked as PROCESSED (item='{}', amount={})",
                event.getOrderId(),
                event.getItem(),
                event.getAmount());
    }
}
