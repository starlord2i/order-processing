package com.example.orderprocessing.kafka.producer;

import com.example.orderprocessing.config.KafkaTopicProperties;
import com.example.orderprocessing.domain.event.OrderEvent;
import com.example.orderprocessing.domain.model.Order;
import com.example.orderprocessing.domain.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Publishes order lifecycle events to the {@code order-events} Kafka topic.
 */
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

    /**
     * Builds an {@link OrderEvent} from the domain order and publishes it asynchronously.
     */
    public void publishOrderCreated(Order order) {
        OrderEvent event = new OrderEvent(
                order.getOrderId(),
                order.getCustomerId(),
                order.getItem(),
                order.getAmount(),
                order.getStatus(),
                "ORDER_CREATED");

        String topic = topicProperties.getOrderEvents();
        log.info("Publishing ORDER_CREATED event to topic='{}' for orderId={}", topic, order.getOrderId());

        CompletableFuture<SendResult<String, OrderEvent>> future =
                kafkaTemplate.send(topic, order.getOrderId(), event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error(
                        "Failed to publish order event for orderId={} to topic='{}': {}",
                        order.getOrderId(),
                        topic,
                        ex.getMessage(),
                        ex);
            } else {
                log.info(
                        "Published order event for orderId={} to topic='{}' partition={} offset={}",
                        order.getOrderId(),
                        topic,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
                order.updateStatus(OrderStatus.PUBLISHED);
            }
        });
    }
}
