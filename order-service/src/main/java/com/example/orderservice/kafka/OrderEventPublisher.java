package com.example.orderservice.kafka;

import com.example.orderprocessing.common.event.OrderEvent;
import com.example.orderprocessing.common.model.OrderStatus;
import com.example.orderservice.config.KafkaTopicProperties;
import com.example.orderservice.domain.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private final KafkaTopicProperties topicProperties;

    public OrderEventPublisher(
            KafkaTemplate<String, OrderEvent> kafkaTemplate,
            KafkaTopicProperties topicProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
    }

    public void publishOrderCreated(Order order) {
        OrderEvent event = new OrderEvent(
                order.getOrderId(),
                order.getCustomerId(),
                order.getItem(),
                order.getAmount(),
                order.getStatus(),
                "ORDER_CREATED");

        String topic = topicProperties.getOrderEvents();
        log.info("Publishing ORDER_CREATED to topic='{}' for orderId={}", topic, order.getOrderId());

        CompletableFuture<SendResult<String, OrderEvent>> future =
                kafkaTemplate.send(topic, order.getOrderId(), event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish orderId={} to '{}': {}", order.getOrderId(), topic, ex.getMessage(), ex);
            } else {
                log.info(
                        "Published orderId={} to '{}' partition={} offset={}",
                        order.getOrderId(),
                        topic,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
                order.updateStatus(OrderStatus.PUBLISHED);
            }
        });
    }
}
