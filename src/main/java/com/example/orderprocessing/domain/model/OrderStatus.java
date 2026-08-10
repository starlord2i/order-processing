package com.example.orderprocessing.domain.model;

/**
 * Lifecycle status of an order as it moves through the processing pipeline.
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
