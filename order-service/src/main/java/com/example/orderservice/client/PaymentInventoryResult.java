package com.example.orderservice.client;

import com.example.orderprocessing.common.dto.AuthorizeResponse;
import com.example.orderservice.domain.Order;

public class PaymentInventoryResult {

    private final String orderId;
    private final boolean paymentAuthorized;
    private final boolean inventoryReserved;
    private final boolean fallbackUsed;
    private final String message;

    public PaymentInventoryResult(
            String orderId,
            boolean paymentAuthorized,
            boolean inventoryReserved,
            boolean fallbackUsed,
            String message) {
        this.orderId = orderId;
        this.paymentAuthorized = paymentAuthorized;
        this.inventoryReserved = inventoryReserved;
        this.fallbackUsed = fallbackUsed;
        this.message = message;
    }

    public static PaymentInventoryResult from(AuthorizeResponse response) {
        return new PaymentInventoryResult(
                response.getOrderId(),
                response.isPaymentAuthorized(),
                response.isInventoryReserved(),
                false,
                response.getMessage());
    }

    public static PaymentInventoryResult fallback(Order order, String reason) {
        return new PaymentInventoryResult(
                order.getOrderId(), false, false, true, "Fallback applied: " + reason);
    }

    public String getOrderId() {
        return orderId;
    }

    public boolean isPaymentAuthorized() {
        return paymentAuthorized;
    }

    public boolean isInventoryReserved() {
        return inventoryReserved;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "PaymentInventoryResult{orderId='%s', paymentAuthorized=%s, inventoryReserved=%s, fallbackUsed=%s, message='%s'}"
                .formatted(orderId, paymentAuthorized, inventoryReserved, fallbackUsed, message);
    }
}
