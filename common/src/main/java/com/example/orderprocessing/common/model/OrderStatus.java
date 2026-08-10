package com.example.orderprocessing.common.model;

/**
 * Shared order lifecycle statuses across microservices.
 */
public enum OrderStatus {
    RECEIVED,
    PAYMENT_AUTHORIZED,
    PAYMENT_FALLBACK,
    INVENTORY_RESERVED,
    PUBLISHED,
    PROCESSED,
    FAILED
}
