# Order Processing Service

Production-oriented Spring Boot 3.x backend for resilient order intake, built with Java 17, Resilience4j, and Apache Kafka.

A separate learning app for JWT login and API security lives in [`jwt-auth-lab/`](jwt-auth-lab/README.md) (its own Maven project; extract it to another GitHub repo using the steps in that README).

## Architecture

```
POST /api/orders
        │
        ▼
  OrderController ──► OrderService
                          │
                          ├─► PaymentInventoryClient (Retry + CircuitBreaker + Fallback)
                          │
                          └─► OrderEventPublisher ──► topic: order-events
                                                            │
                                                            ▼
                                                    OrderEventListener
                                                            │
                                              (on failure after retries)
                                                            ▼
                                                    topic: order-events.DLQ
```

### Packages

| Package | Responsibility |
|---------|----------------|
| `api` | REST controller, DTOs, `@ControllerAdvice` exception handling |
| `domain` | Order model, status enum, Kafka event payload |
| `service` | Order intake orchestration |
| `client` | Mock payment/inventory client with Resilience4j |
| `kafka.config` | Topic provisioning, DLQ error handler |
| `kafka.producer` | Order event publisher |
| `kafka.consumer` | Order event listener |
| `config` | Typed application properties |

## Prerequisites

- JDK 17+
- Maven 3.9+
- Docker & Docker Compose

## Local infrastructure

Start Kafka, ZooKeeper, and Kafka UI:

```bash
docker compose up -d
```

| Service   | URL / Port              |
|-----------|-------------------------|
| Kafka     | `localhost:9092`        |
| ZooKeeper | `localhost:2181`        |
| Kafka UI  | http://localhost:8090   |

Stop and remove containers:

```bash
docker compose down -v
```

## Run the application

```bash
./mvnw spring-boot:run
# or
mvn spring-boot:run
```

Optional: lower the simulated downstream failure rate (default `0.3`):

```bash
DOWNSTREAM_FAILURE_RATE=0 mvn spring-boot:run
```

## API

### Create order

```bash
curl -s -X POST http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "orderId": "ORD-1001",
    "customerId": "CUST-42",
    "item": "wireless-headphones",
    "amount": 129.99
  }'
```

Successful response (`202 Accepted`):

```json
{
  "orderId": "ORD-1001",
  "customerId": "CUST-42",
  "item": "wireless-headphones",
  "amount": 129.99,
  "status": "INVENTORY_RESERVED",
  "createdAt": "2026-08-10T15:00:00Z",
  "message": "Order accepted and queued for asynchronous processing"
}
```

When the circuit breaker / retries fall back, status is `PAYMENT_FALLBACK` and the message indicates degraded (manual-review) mode.

### Force a DLQ message

Publish an order with item `FORCE_DLQ`. The listener throws after consumption retries and the record is routed to `order-events.DLQ` (visible in Kafka UI).

```bash
curl -s -X POST http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "orderId": "ORD-DLQ-1",
    "customerId": "CUST-99",
    "item": "FORCE_DLQ",
    "amount": 9.99
  }'
```

## Resilience4j

Configured instance: `paymentInventoryService`

- **Retry**: 3 attempts, exponential backoff starting at 500 ms
- **Circuit Breaker**: 50% failure threshold over a 10-call sliding window; 10 s open state
- **Fallback**: returns a degraded `PaymentInventoryResult` so the order is still accepted and published

Actuator endpoints (circuit breakers, retries, health):

- http://localhost:8080/actuator/health
- http://localhost:8080/actuator/circuitbreakers
- http://localhost:8080/actuator/retries

## Kafka topics

| Topic              | Purpose                                      |
|--------------------|----------------------------------------------|
| `order-events`     | Primary order lifecycle events               |
| `order-events.DLQ` | Dead-letter queue for failed consumption     |

Consumer error handling uses `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` (2 retries, 1 s backoff, then DLQ).

## Build & test

```bash
mvn clean verify
```
