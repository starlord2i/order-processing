package com.example.orderprocessing.common.dto;

/**
 * Shared authorize response from payment-inventory-service.
 */
public class AuthorizeResponse {

    private String orderId;
    private boolean paymentAuthorized;
    private boolean inventoryReserved;
    private String message;

    public AuthorizeResponse() {
    }

    public AuthorizeResponse(
            String orderId,
            boolean paymentAuthorized,
            boolean inventoryReserved,
            String message) {
        this.orderId = orderId;
        this.paymentAuthorized = paymentAuthorized;
        this.inventoryReserved = inventoryReserved;
        this.message = message;
    }

    public static AuthorizeResponse success(String orderId) {
        return new AuthorizeResponse(orderId, true, true, "Payment authorized and inventory reserved");
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public boolean isPaymentAuthorized() {
        return paymentAuthorized;
    }

    public void setPaymentAuthorized(boolean paymentAuthorized) {
        this.paymentAuthorized = paymentAuthorized;
    }

    public boolean isInventoryReserved() {
        return inventoryReserved;
    }

    public void setInventoryReserved(boolean inventoryReserved) {
        this.inventoryReserved = inventoryReserved;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    @Override
    public String toString() {
        return "AuthorizeResponse{orderId='%s', paymentAuthorized=%s, inventoryReserved=%s, message='%s'}"
                .formatted(orderId, paymentAuthorized, inventoryReserved, message);
    }
}
