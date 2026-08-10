package com.example.orderprocessing.client;

import com.example.orderprocessing.domain.model.Order;

/**
 * Result of a payment authorization + inventory reservation call.
 */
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

    public static PaymentInventoryResult success(Order order) {
        return new PaymentInventoryResult(
                order.getOrderId(),
                true,
                true,
                false,
                "Payment authorized and inventory reserved");
    }

    public static PaymentInventoryResult fallback(Order order, String reason) {
        return new PaymentInventoryResult(
                order.getOrderId(),
                false,
                false,
                true,
                "Fallback applied: " + reason);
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
