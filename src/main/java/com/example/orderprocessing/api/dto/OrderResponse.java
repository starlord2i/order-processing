package com.example.orderprocessing.api.dto;

import com.example.orderprocessing.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * API response returned after an order has been accepted for processing.
 */
public class OrderResponse {

    private final String orderId;
    private final String customerId;
    private final String item;
    private final BigDecimal amount;
    private final OrderStatus status;
    private final Instant createdAt;
    private final String message;

    public OrderResponse(
            String orderId,
            String customerId,
            String item,
            BigDecimal amount,
            OrderStatus status,
            Instant createdAt,
            String message) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.item = item;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
        this.message = message;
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

    public String getMessage() {
        return message;
    }
}
