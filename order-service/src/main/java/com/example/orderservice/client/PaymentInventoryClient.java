package com.example.orderservice.client;

import com.example.orderprocessing.common.dto.AuthorizeRequest;
import com.example.orderprocessing.common.dto.AuthorizeResponse;
import com.example.orderservice.domain.Order;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * HTTP client to payment-inventory-service protected by Retry + CircuitBreaker.
 */
@Component
public class PaymentInventoryClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentInventoryClient.class);
    private static final String INSTANCE = "paymentInventoryService";

    private final RestClient restClient;

    public PaymentInventoryClient(RestClient paymentInventoryRestClient) {
        this.restClient = paymentInventoryRestClient;
    }

    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "authorizeFallback")
    public PaymentInventoryResult authorizeAndReserve(Order order) {
        log.info("Calling payment-inventory-service for orderId={}", order.getOrderId());

        AuthorizeRequest body = new AuthorizeRequest(
                order.getOrderId(), order.getCustomerId(), order.getItem(), order.getAmount());

        try {
            AuthorizeResponse response = restClient.post()
                    .uri("/api/v1/authorize")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(AuthorizeResponse.class);

            if (response == null) {
                throw new DownstreamServiceException("Empty response from payment-inventory-service");
            }

            PaymentInventoryResult result = PaymentInventoryResult.from(response);
            log.info("payment-inventory-service succeeded for orderId={}: {}", order.getOrderId(), result);
            return result;
        } catch (RestClientResponseException ex) {
            log.warn(
                    "payment-inventory-service HTTP {} for orderId={}: {}",
                    ex.getStatusCode().value(),
                    order.getOrderId(),
                    ex.getResponseBodyAsString());
            throw new DownstreamServiceException(
                    "payment-inventory-service returned " + ex.getStatusCode().value(), ex);
        } catch (RestClientException ex) {
            log.warn("payment-inventory-service call failed for orderId={}: {}", order.getOrderId(), ex.getMessage());
            throw new DownstreamServiceException("payment-inventory-service unreachable", ex);
        }
    }

    @SuppressWarnings("unused")
    private PaymentInventoryResult authorizeFallback(Order order, Throwable cause) {
        boolean circuitOpen = cause instanceof CallNotPermittedException;
        String reason = circuitOpen
                ? "circuit breaker OPEN – call not permitted"
                : "retries exhausted: " + cause.getMessage();
        log.error(
                "Fallback for orderId={} (circuitOpen={}): {}",
                order.getOrderId(),
                circuitOpen,
                reason,
                cause);
        return PaymentInventoryResult.fallback(order, reason);
    }
}
