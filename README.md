# Order Processing Microservices

Java 17 / Spring Boot 3.3 microservices for resilient order intake with Resilience4j and Apache Kafka.

## Architecture

```
                 POST /api/orders
                        │
                        ▼
               ┌─────────────────┐     HTTP /api/v1/authorize     ┌──────────────────────────┐
               │  order-service  │ ─────────────────────────────► │ payment-inventory-service│
               │     :8080       │ ◄── Resilience4j Retry+CB ─── │         :8082            │
               └────────┬────────┘                                └──────────────────────────┘
                        │ publish ORDER_CREATED
                        ▼
                 topic: order-events
                        │
                        ▼
               ┌────────────────────────┐
               │ order-processor-service│
               │         :8081          │
               └────────────┬───────────┘
                            │ on hard failure
                            ▼
                   topic: order-events.DLQ
```

| Module | Port | Role |
|--------|------|------|
| `common` | — | Shared `OrderEvent`, authorize DTOs, `OrderStatus` |
| `order-service` | 8080 | REST intake, resilient HTTP client, Kafka publisher |
| `payment-inventory-service` | 8082 | Payment auth + inventory reservation API |
| `order-processor-service` | 8081 | Kafka consumer + DLQ |

## Prerequisites

- JDK 17+
- Docker Desktop (for Kafka + optional full stack) **or** native Kafka / Kafdrop JAR
- Maven wrapper included (`./mvnw`)

## Quick start (local JVM)

### 1. Start Kafka

```bash
# Docker (if virtualization works)
docker compose up -d kafka kafka-ui

# OR native Kafka (no Docker)
./scripts/start-kafka-native.sh
```

### 2. Start all microservices

```bash
./scripts/start-microservices.sh
# stop: ./scripts/stop-microservices.sh
```

Or separately:

```bash
./mvnw -pl payment-inventory-service spring-boot:run
./mvnw -pl order-processor-service spring-boot:run
./mvnw -pl order-service spring-boot:run
```

### 3. Place an order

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

| URL | Service |
|-----|---------|
| http://localhost:8080 | order-service |
| http://localhost:8081 | order-processor-service |
| http://localhost:8082 | payment-inventory-service |
| http://localhost:8090 | Kafka UI (Docker) |

Force DLQ: set `"item": "FORCE_DLQ"`.

## Full Docker Compose stack

```bash
docker compose up -d --build
```

## Build & test

```bash
./mvnw clean verify
```

## Resilience

`order-service` calls `payment-inventory-service` via `RestClient` with:

- **Retry** (3 attempts, exponential backoff)
- **Circuit Breaker** (fallback → accept order in degraded `PAYMENT_FALLBACK` mode)

Actuator: http://localhost:8080/actuator/circuitbreakers

## Debug

See `docs/DEBUG.md`. In VS Code/Cursor use **Debug Order Service** from `.vscode/launch.json`.
