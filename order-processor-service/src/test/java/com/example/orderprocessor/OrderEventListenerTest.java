package com.example.orderprocessor;

import com.example.orderprocessing.common.event.OrderEvent;
import com.example.orderprocessing.common.model.OrderStatus;
import com.example.orderprocessor.config.KafkaTopicProperties;
import com.example.orderprocessor.kafka.OrderEventListener;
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
        listener = new OrderEventListener(props);
    }

    @Test
    void processEvent_ok() {
        OrderEvent event = new OrderEvent(
                "ORD-10", "CUST-10", "headphones", new BigDecimal("99.00"),
                OrderStatus.INVENTORY_RESERVED, "ORDER_CREATED");
        assertThatCode(() -> listener.processEvent(event)).doesNotThrowAnyException();
    }

    @Test
    void processEvent_forceDlq() {
        OrderEvent event = new OrderEvent(
                "ORD-DLQ", "CUST-99", OrderEventListener.FORCE_FAILURE_ITEM, new BigDecimal("1.00"),
                OrderStatus.RECEIVED, "ORDER_CREATED");
        assertThatThrownBy(() -> listener.processEvent(event))
                .isInstanceOf(IllegalStateException.class);
    }
}
