package com.example.orderservice.service;

import com.example.orderprocessing.common.model.OrderStatus;
import com.example.orderservice.api.dto.CreateOrderRequest;
import com.example.orderservice.api.dto.OrderResponse;
import com.example.orderservice.api.exception.InvalidOrderException;
import com.example.orderservice.api.exception.OrderProcessingException;
import com.example.orderservice.client.PaymentInventoryClient;
import com.example.orderservice.client.PaymentInventoryResult;
import com.example.orderservice.domain.Order;
import com.example.orderservice.kafka.OrderEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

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
        log.info("Starting order pipeline for orderId={}", request.getOrderId());

        Order order = new Order(
                request.getOrderId(), request.getCustomerId(), request.getItem(), request.getAmount());

        if (order.getAmount().scale() > 2) {
            throw new InvalidOrderException("amount must have at most 2 decimal places");
        }

        PaymentInventoryResult downstreamResult;
        try {
            downstreamResult = paymentInventoryClient.authorizeAndReserve(order);
        } catch (Exception ex) {
            throw new OrderProcessingException(
                    "Unable to process order " + order.getOrderId() + " due to downstream failure", ex);
        }

        log.info("Downstream result for orderId={}: {}", order.getOrderId(), downstreamResult);
        if (downstreamResult.isFallbackUsed()) {
            order.updateStatus(OrderStatus.PAYMENT_FALLBACK);
        } else {
            order.updateStatus(OrderStatus.PAYMENT_AUTHORIZED);
            if (downstreamResult.isInventoryReserved()) {
                order.updateStatus(OrderStatus.INVENTORY_RESERVED);
            }
        }

        try {
            orderEventPublisher.publishOrderCreated(order);
        } catch (Exception ex) {
            order.updateStatus(OrderStatus.FAILED);
            throw new OrderProcessingException(
                    "Order " + order.getOrderId() + " could not be published to the event bus", ex);
        }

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
}
