package com.example.orderprocessing.kafka.consumer;

import com.example.orderprocessing.config.KafkaTopicProperties;
import com.example.orderprocessing.domain.event.OrderEvent;
import com.example.orderprocessing.domain.model.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderEventListenerTest {

    private OrderEventListener listener;

    @BeforeEach
    void setUp() {
        KafkaTopicProperties props = new KafkaTopicProperties();
        props.setOrderEvents("order-events");
        props.setOrderEventsDlq("order-events.DLQ");
        listener = new OrderEventListener(props);
    }

    @Test
    void processEvent_acceptsValidEvent() {
        OrderEvent event = new OrderEvent(
                "ORD-10", "CUST-10", "headphones", new BigDecimal("99.00"),
                OrderStatus.INVENTORY_RESERVED, "ORDER_CREATED");

        assertThatCode(() -> listener.processEvent(event)).doesNotThrowAnyException();
    }

    @Test
    void processEvent_forceDlqItem_throws() {
        OrderEvent event = new OrderEvent(
                "ORD-DLQ", "CUST-99", OrderEventListener.FORCE_FAILURE_ITEM, new BigDecimal("1.00"),
                OrderStatus.RECEIVED, "ORDER_CREATED");

        assertThatThrownBy(() -> listener.processEvent(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Forced processing failure");
    }

    @Test
    void processEvent_missingOrderId_throws() {
        OrderEvent event = new OrderEvent();
        event.setItem("x");

        assertThatThrownBy(() -> listener.processEvent(event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("orderId");
    }
}
