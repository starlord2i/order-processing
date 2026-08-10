package com.example.orderprocessor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class ProcessorHomeController {

    @GetMapping("/")
    public Map<String, Object> home() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "order-processor-service");
        body.put("status", "UP");
        body.put("consumes", "order-events");
        body.put("dlq", "order-events.DLQ");
        return body;
    }
}
