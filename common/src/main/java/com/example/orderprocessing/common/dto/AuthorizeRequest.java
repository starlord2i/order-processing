package com.example.orderprocessing.common.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Shared authorize request between order-service and payment-inventory-service.
 */
public class AuthorizeRequest {

    @NotBlank
    @Size(max = 64)
    private String orderId;

    @NotBlank
    @Size(max = 64)
    private String customerId;

    @NotBlank
    @Size(max = 256)
    private String item;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;

    public AuthorizeRequest() {
    }

    public AuthorizeRequest(String orderId, String customerId, String item, BigDecimal amount) {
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
}
