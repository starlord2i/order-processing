package com.example.orderprocessing.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Inbound payload for creating a new order via POST /api/orders.
 */
public class CreateOrderRequest {

    @NotBlank(message = "orderId is required")
    @Size(max = 64, message = "orderId must be at most 64 characters")
    private String orderId;

    @NotBlank(message = "customerId is required")
    @Size(max = 64, message = "customerId must be at most 64 characters")
    private String customerId;

    @NotBlank(message = "item is required")
    @Size(max = 256, message = "item must be at most 256 characters")
    private String item;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    private BigDecimal amount;

    public CreateOrderRequest() {
    }

    public CreateOrderRequest(String orderId, String customerId, String item, BigDecimal amount) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.item = item;
        this.amount = amount;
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

    @Override
    public String toString() {
        return "CreateOrderRequest{orderId='%s', customerId='%s', item='%s', amount=%s}"
                .formatted(orderId, customerId, item, amount);
    }
}
