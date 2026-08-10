package com.example.orderservice.service;

import com.example.orderprocessing.common.model.OrderStatus;
import com.example.orderservice.api.dto.CreateOrderRequest;
import com.example.orderservice.api.exception.InvalidOrderException;
import com.example.orderservice.client.PaymentInventoryClient;
import com.example.orderservice.client.PaymentInventoryResult;
import com.example.orderservice.domain.Order;
import com.example.orderservice.kafka.OrderEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private PaymentInventoryClient paymentInventoryClient;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(paymentInventoryClient, orderEventPublisher);
    }

    @Test
    void processOrder_happyPath() {
        when(paymentInventoryClient.authorizeAndReserve(any(Order.class)))
                .thenAnswer(inv -> new PaymentInventoryResult(
                        inv.getArgument(0, Order.class).getOrderId(),
                        true, true, false, "ok"));

        var response = orderService.processOrder(
                new CreateOrderRequest("ORD-1", "CUST-1", "widget", new BigDecimal("19.99")));

        assertThat(response.getStatus()).isEqualTo(OrderStatus.INVENTORY_RESERVED);
        verify(orderEventPublisher).publishOrderCreated(any(Order.class));
    }

    @Test
    void processOrder_rejectsBadScale() {
        assertThatThrownBy(() -> orderService.processOrder(
                new CreateOrderRequest("ORD-3", "CUST-3", "item", new BigDecimal("10.999"))))
                .isInstanceOf(InvalidOrderException.class);
    }
}
