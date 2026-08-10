package com.example.orderprocessor.kafka;

import com.example.orderprocessing.common.event.OrderEvent;
import com.example.orderprocessing.common.model.OrderStatus;
import com.example.orderprocessor.config.KafkaTopicProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    /** Demo hook to force DLQ routing. */
    public static final String FORCE_FAILURE_ITEM = "FORCE_DLQ";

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
                    "Successfully processed orderId={} (status → {})",
                    event.getOrderId(),
                    OrderStatus.PROCESSED);
        } finally {
            MDC.remove("orderId");
        }
    }

    public void processEvent(OrderEvent event) {
        if (event.getOrderId() == null || event.getOrderId().isBlank()) {
            throw new IllegalArgumentException("Order event is missing required orderId");
        }
        if (FORCE_FAILURE_ITEM.equals(event.getItem())) {
            log.error(
                    "Force-failure item for orderId={} – throwing to exercise DLQ ('{}')",
                    event.getOrderId(),
                    topicProperties.getOrderEventsDlq());
            throw new IllegalStateException(
                    "Forced processing failure for DLQ demonstration, orderId=" + event.getOrderId());
        }

        log.info(
                "Order {} marked as PROCESSED (item='{}', amount={})",
                event.getOrderId(),
                event.getItem(),
                event.getAmount());
    }
}
