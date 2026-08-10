package com.example.orderservice.domain;

import com.example.orderprocessing.common.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public class Order {

    private final String orderId;
    private final String customerId;
    private final String item;
    private final BigDecimal amount;
    private OrderStatus status;
    private final Instant createdAt;

    public Order(String orderId, String customerId, String item, BigDecimal amount) {
        this.orderId = Objects.requireNonNull(orderId);
        this.customerId = Objects.requireNonNull(customerId);
        this.item = Objects.requireNonNull(item);
        this.amount = Objects.requireNonNull(amount);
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
        this.status = Objects.requireNonNull(newStatus);
    }
}
