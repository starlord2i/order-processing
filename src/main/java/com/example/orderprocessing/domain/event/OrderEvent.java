package com.example.orderprocessing.domain.event;

import com.example.orderprocessing.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Event published to Kafka when an order is accepted into the processing pipeline.
 */
public class OrderEvent {

    private String orderId;
    private String customerId;
    private String item;
    private BigDecimal amount;
    private OrderStatus status;
    private Instant eventTimestamp;
    private String eventType;

    public OrderEvent() {
        // Required for Jackson deserialization
    }

    public OrderEvent(
            String orderId,
            String customerId,
            String item,
            BigDecimal amount,
            OrderStatus status,
            String eventType) {
        this.orderId = Objects.requireNonNull(orderId);
        this.customerId = Objects.requireNonNull(customerId);
        this.item = Objects.requireNonNull(item);
        this.amount = Objects.requireNonNull(amount);
        this.status = Objects.requireNonNull(status);
        this.eventType = Objects.requireNonNull(eventType);
        this.eventTimestamp = Instant.now();
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getItem() {
        return item;
    }

    public void setItem(String item) {
        this.item = item;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public void setEventTimestamp(Instant eventTimestamp) {
        this.eventTimestamp = eventTimestamp;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    @Override
    public String toString() {
        return "OrderEvent{orderId='%s', customerId='%s', item='%s', amount=%s, status=%s, eventType='%s', eventTimestamp=%s}"
                .formatted(orderId, customerId, item, amount, status, eventType, eventTimestamp);
    }
}
