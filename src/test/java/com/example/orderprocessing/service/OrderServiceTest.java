package com.example.orderprocessing.service;

import com.example.orderprocessing.api.dto.CreateOrderRequest;
import com.example.orderprocessing.api.dto.OrderResponse;
import com.example.orderprocessing.api.exception.InvalidOrderException;
import com.example.orderprocessing.client.PaymentInventoryClient;
import com.example.orderprocessing.client.PaymentInventoryResult;
import com.example.orderprocessing.domain.model.Order;
import com.example.orderprocessing.domain.model.OrderStatus;
import com.example.orderprocessing.kafka.producer.OrderEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
    void processOrder_happyPath_publishesEventAndReturnsAcceptedResponse() {
        CreateOrderRequest request = new CreateOrderRequest(
                "ORD-1", "CUST-1", "widget", new BigDecimal("19.99"));

        when(paymentInventoryClient.authorizeAndReserve(any(Order.class)))
                .thenAnswer(invocation -> PaymentInventoryResult.success(invocation.getArgument(0)));

        OrderResponse response = orderService.processOrder(request);

        assertThat(response.getOrderId()).isEqualTo("ORD-1");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.INVENTORY_RESERVED);
        assertThat(response.getMessage()).contains("queued for asynchronous processing");

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderEventPublisher).publishOrderCreated(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getOrderId()).isEqualTo("ORD-1");
    }

    @Test
    void processOrder_whenDownstreamFallsBack_marksPaymentFallback() {
        CreateOrderRequest request = new CreateOrderRequest(
                "ORD-2", "CUST-2", "gadget", new BigDecimal("49.50"));

        when(paymentInventoryClient.authorizeAndReserve(any(Order.class)))
                .thenAnswer(invocation ->
                        PaymentInventoryResult.fallback(invocation.getArgument(0), "circuit open"));

        OrderResponse response = orderService.processOrder(request);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.PAYMENT_FALLBACK);
        assertThat(response.getMessage()).contains("degraded mode");
        verify(orderEventPublisher).publishOrderCreated(any(Order.class));
    }

    @Test
    void processOrder_rejectsAmountWithTooManyDecimals() {
        CreateOrderRequest request = new CreateOrderRequest(
                "ORD-3", "CUST-3", "item", new BigDecimal("10.999"));

        assertThatThrownBy(() -> orderService.processOrder(request))
                .isInstanceOf(InvalidOrderException.class)
                .hasMessageContaining("2 decimal places");
    }
}
