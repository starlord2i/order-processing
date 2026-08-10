package com.example.orderprocessing.api;

import com.example.orderprocessing.api.dto.CreateOrderRequest;
import com.example.orderprocessing.api.dto.OrderResponse;
import com.example.orderprocessing.service.OrderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API for accepting customer orders into the resilient processing pipeline.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        MDC.put("orderId", request.getOrderId());
        try {
            log.info("Received create-order request: {}", request);
            OrderResponse response = orderService.processOrder(request);
            log.info("Order accepted successfully: orderId={}, status={}", response.getOrderId(), response.getStatus());
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        } finally {
            MDC.remove("orderId");
        }
    }
}
