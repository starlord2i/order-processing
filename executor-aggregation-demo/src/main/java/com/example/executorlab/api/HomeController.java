package com.example.executorlab.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Browser-friendly landing page so opening http://localhost:8081/ does not 404/500.
 */
@RestController
public class HomeController {

    @GetMapping("/")
    public Map<String, Object> home() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "executor-aggregation-demo");
        body.put("status", "UP");
        body.put("message", "Custom ThreadPoolExecutor lab — use the API endpoints below");
        body.put("endpoints", Map.of(
                "POST /api/aggregate", "Fan-out to pricing + inventory + shipping",
                "GET /api/aggregate/pool", "Thread pool snapshot",
                "POST /api/aggregate/saturate?tasks=8&sleepMs=3000", "Force rejection",
                "GET /actuator/health", "Health check"
        ));
        body.put("example", Map.of(
                "method", "POST",
                "url", "/api/aggregate",
                "body", Map.of("productId", "SKU-42")
        ));
        return body;
    }
}
