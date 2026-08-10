package com.example.paymentinventory.service;

import com.example.orderprocessing.common.dto.AuthorizeRequest;
import com.example.orderprocessing.common.dto.AuthorizeResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class PaymentInventoryService {

    private static final Logger log = LoggerFactory.getLogger(PaymentInventoryService.class);

    private final double failureRate;

    public PaymentInventoryService(@Value("${app.failure-rate:0.3}") double failureRate) {
        this.failureRate = Math.max(0.0, Math.min(1.0, failureRate));
        log.info("PaymentInventoryService failureRate={}", this.failureRate);
    }

    public AuthorizeResponse authorize(AuthorizeRequest request) {
        log.info(
                "Authorizing payment/inventory for orderId={}, customerId={}, amount={}",
                request.getOrderId(),
                request.getCustomerId(),
                request.getAmount());

        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            log.warn("Simulated downstream failure for orderId={}", request.getOrderId());
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment/inventory temporarily unavailable for order " + request.getOrderId());
        }

        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Interrupted", e);
        }

        AuthorizeResponse response = AuthorizeResponse.success(request.getOrderId());
        log.info("Authorization succeeded for orderId={}: {}", request.getOrderId(), response);
        return response;
    }
}
