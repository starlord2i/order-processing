package com.example.orderprocessing.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Core order domain entity representing a customer purchase request.
 */
public class Order {

    private final String orderId;
    private final String customerId;
    private final String item;
    private final BigDecimal amount;
    private OrderStatus status;
    private final Instant createdAt;

    public Order(String orderId, String customerId, String item, BigDecimal amount) {
        this.orderId = Objects.requireNonNull(orderId, "orderId must not be null");
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        this.item = Objects.requireNonNull(item, "item must not be null");
        this.amount = Objects.requireNonNull(amount, "amount must not be null");
        this.status = OrderStatus.RECEIVED;
        this.createdAt = Instant.now();
    }

    public String getOrderId() {
        return orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getItem() {
        return item;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void updateStatus(OrderStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus, "status must not be null");
    }

    @Override
    public String toString() {
        return "Order{orderId='%s', customerId='%s', item='%s', amount=%s, status=%s, createdAt=%s}"
                .formatted(orderId, customerId, item, amount, status, createdAt);
    }
}
