package com.example.orderprocessing.service;

import com.example.orderprocessing.api.dto.CreateOrderRequest;
import com.example.orderprocessing.api.dto.OrderResponse;
import com.example.orderprocessing.api.exception.InvalidOrderException;
import com.example.orderprocessing.api.exception.OrderProcessingException;
import com.example.orderprocessing.client.PaymentInventoryClient;
import com.example.orderprocessing.client.PaymentInventoryResult;
import com.example.orderprocessing.domain.model.Order;
import com.example.orderprocessing.domain.model.OrderStatus;
import com.example.orderprocessing.kafka.producer.OrderEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Orchestrates the order intake pipeline:
 * validate → authorize payment/inventory (resilient) → publish Kafka event.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final PaymentInventoryClient paymentInventoryClient;
    private final OrderEventPublisher orderEventPublisher;

    public OrderService(
            PaymentInventoryClient paymentInventoryClient,
            OrderEventPublisher orderEventPublisher) {
        this.paymentInventoryClient = paymentInventoryClient;
        this.orderEventPublisher = orderEventPublisher;
    }

    public OrderResponse processOrder(CreateOrderRequest request) {
        log.info("Starting order processing pipeline for orderId={}", request.getOrderId());

        Order order = toDomain(request);
        validateBusinessRules(order);

        PaymentInventoryResult downstreamResult = callDownstream(order);
        applyDownstreamResult(order, downstreamResult);

        publishEvent(order);

        String message = downstreamResult.isFallbackUsed()
                ? "Order accepted in degraded mode – queued for manual review"
                : "Order accepted and queued for asynchronous processing";

        log.info(
                "Order pipeline complete for orderId={}, status={}, fallback={}",
                order.getOrderId(),
                order.getStatus(),
                downstreamResult.isFallbackUsed());

        return new OrderResponse(
                order.getOrderId(),
                order.getCustomerId(),
                order.getItem(),
                order.getAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                message);
    }

    private Order toDomain(CreateOrderRequest request) {
        return new Order(
                request.getOrderId(),
                request.getCustomerId(),
                request.getItem(),
                request.getAmount());
    }

    private void validateBusinessRules(Order order) {
        if (order.getAmount().scale() > 2) {
            throw new InvalidOrderException("amount must have at most 2 decimal places");
        }
        log.debug("Business-rule validation passed for orderId={}", order.getOrderId());
    }

    private PaymentInventoryResult callDownstream(Order order) {
        log.info("Invoking resilient payment/inventory client for orderId={}", order.getOrderId());
        try {
            return paymentInventoryClient.authorizeAndReserve(order);
        } catch (Exception ex) {
            // Fallback should normally absorb failures; this is a last-resort guard.
            log.error(
                    "Unexpected error from payment/inventory client for orderId={}",
                    order.getOrderId(),
                    ex);
            throw new OrderProcessingException(
                    "Unable to process order " + order.getOrderId() + " due to downstream failure",
                    ex);
        }
    }

    private void applyDownstreamResult(Order order, PaymentInventoryResult result) {
        log.info("Downstream result for orderId={}: {}", order.getOrderId(), result);
        if (result.isFallbackUsed()) {
            order.updateStatus(OrderStatus.PAYMENT_FALLBACK);
        } else {
            order.updateStatus(OrderStatus.PAYMENT_AUTHORIZED);
            if (result.isInventoryReserved()) {
                order.updateStatus(OrderStatus.INVENTORY_RESERVED);
            }
        }
    }

    private void publishEvent(Order order) {
        try {
            orderEventPublisher.publishOrderCreated(order);
        } catch (Exception ex) {
            log.error("Failed to publish Kafka event for orderId={}", order.getOrderId(), ex);
            order.updateStatus(OrderStatus.FAILED);
            throw new OrderProcessingException(
                    "Order " + order.getOrderId() + " could not be published to the event bus",
                    ex);
        }
    }
}
