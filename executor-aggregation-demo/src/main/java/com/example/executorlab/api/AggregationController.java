package com.example.executorlab.api;

import com.example.executorlab.api.dto.AggregationRequest;
import com.example.executorlab.api.dto.AggregationResponse;
import com.example.executorlab.executor.ObservableThreadPoolExecutor;
import com.example.executorlab.service.DownstreamAggregationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST entry point for fan-out aggregation and pool saturation experiments.
 */
@RestController
@RequestMapping("/api/aggregate")
@Validated
public class AggregationController {

    private static final Logger log = LoggerFactory.getLogger(AggregationController.class);

    private final DownstreamAggregationService aggregationService;

    public AggregationController(DownstreamAggregationService aggregationService) {
        this.aggregationService = aggregationService;
    }

    /**
     * Fan-out to pricing + inventory + shipping on the custom ThreadPoolExecutor, then aggregate.
     */
    @PostMapping
    public ResponseEntity<AggregationResponse> aggregate(@Valid @RequestBody AggregationRequest request) {
        // BREAKPOINT #CONTROLLER — Step Into aggregate() to follow submit → queue → worker
        log.info("HTTP aggregate request productId={} on thread={}",
                request.getProductId(), Thread.currentThread().getName());
        AggregationResponse response = aggregationService.aggregate(request.getProductId());
        return ResponseEntity.ok(response);
    }

    /** Live pool metrics for watching queue depth while debugging. */
    @GetMapping("/pool")
    public ObservableThreadPoolExecutor.PoolSnapshot pool() {
        return aggregationService.poolSnapshot();
    }

    /**
     * Intentionally flood the pool to trigger the rejection handler.
     * With defaults (core=2, max=3, queue=2) capacity ≈ 5 in-flight tasks.
     */
    @PostMapping("/saturate")
    public Map<String, Object> saturate(
            @RequestParam(defaultValue = "8") @Min(1) @Max(50) int tasks,
            @RequestParam(defaultValue = "3000") @Min(100) @Max(30_000) long sleepMs) {
        log.info("HTTP saturate tasks={} sleepMs={} on thread={}",
                tasks, sleepMs, Thread.currentThread().getName());
        int accepted = aggregationService.saturate(tasks, sleepMs);
        return Map.of(
                "requested", tasks,
                "accepted", accepted,
                "rejected", tasks - accepted,
                "pool", aggregationService.poolSnapshot());
    }
}
