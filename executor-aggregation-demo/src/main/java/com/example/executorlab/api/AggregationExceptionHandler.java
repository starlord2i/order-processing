package com.example.executorlab.api;

import com.example.executorlab.service.DownstreamAggregationException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class AggregationExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AggregationExceptionHandler.class);

    @ExceptionHandler(DownstreamAggregationException.class)
    public ResponseEntity<Map<String, Object>> handleAggregation(
            DownstreamAggregationException ex, HttpServletRequest request) {
        log.error("Aggregation failure on {} thread={}: {}",
                request.getRequestURI(), Thread.currentThread().getName(), ex.getMessage());
        HttpStatus status = ex.getCause() instanceof java.util.concurrent.RejectedExecutionException
                ? HttpStatus.TOO_MANY_REQUESTS
                : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(error(status, ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(error(HttpStatus.BAD_REQUEST, "Validation failed", request.getRequestURI()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(
            NoResourceFoundException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(error(HttpStatus.NOT_FOUND, "No endpoint at " + request.getRequestURI(), request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleOther(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error on {} thread={}", request.getRequestURI(), Thread.currentThread().getName(), ex);
        return ResponseEntity.internalServerError()
                .body(error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error", request.getRequestURI()));
    }

    private static Map<String, Object> error(HttpStatus status, String message, String path) {
        return Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message,
                "path", path);
    }
}
