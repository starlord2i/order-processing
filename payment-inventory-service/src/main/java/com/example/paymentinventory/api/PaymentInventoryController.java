package com.example.paymentinventory.api;

import com.example.orderprocessing.common.dto.AuthorizeRequest;
import com.example.orderprocessing.common.dto.AuthorizeResponse;
import com.example.paymentinventory.service.PaymentInventoryService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class PaymentInventoryController {

    private static final Logger log = LoggerFactory.getLogger(PaymentInventoryController.class);

    private final PaymentInventoryService paymentInventoryService;

    public PaymentInventoryController(PaymentInventoryService paymentInventoryService) {
        this.paymentInventoryService = paymentInventoryService;
    }

    @GetMapping
    public Map<String, Object> info() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "payment-inventory-service");
        body.put("status", "UP");
        body.put("authorize", "POST /api/v1/authorize");
        return body;
    }

    @PostMapping("/authorize")
    public ResponseEntity<AuthorizeResponse> authorize(@Valid @RequestBody AuthorizeRequest request) {
        MDC.put("orderId", request.getOrderId());
        try {
            log.info("Received authorize request for orderId={}", request.getOrderId());
            return ResponseEntity.ok(paymentInventoryService.authorize(request));
        } finally {
            MDC.remove("orderId");
        }
    }
}
