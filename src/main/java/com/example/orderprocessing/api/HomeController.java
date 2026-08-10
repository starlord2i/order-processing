package com.example.orderprocessing.api;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Root endpoint so browsing http://localhost:8080 does not look like a failure.
 */
@RestController
public class HomeController {

    @GetMapping(value = "/", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> home() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "order-processing");
        body.put("status", "UP");
        body.put("message", "Order Processing API is running");
        body.put("createOrder", "POST /api/orders");
        body.put("health", "/actuator/health");
        body.put("circuitBreakers", "/actuator/circuitbreakers");
        return body;
    }
}
