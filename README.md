# Order Processing Service

Production-oriented Spring Boot 3.x backend for resilient order intake, built with Java 17, Resilience4j, and Apache Kafka.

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

- JDK 17+ (`java -version`)
- Maven is optional — use the included `./mvnw` wrapper
- Docker Desktop is **optional** (only needed for Kafka UI). If Docker fails with “virtualisation support wasn’t detected”, use the **no-Docker** path below.

## Kafka Web UI without Docker (Kafdrop)

If Docker Desktop cannot start (missing virtualization), use **Kafdrop** instead of Provectus Kafka UI.

1. Start the app with embedded Kafka (or native Kafka)
2. In another terminal:

```bash
./scripts/start-kafdrop.sh
```

Then open http://localhost:8090

Windows:

```powershell
# After downloading kafdrop jar into .tools\ (script is bash-oriented on Windows use WSL, or):
java --add-opens=java.base/sun.nio.ch=ALL-UNNAMED -jar .tools\kafdrop-4.2.0.jar --server.port=8090 --kafka.brokerConnect=localhost:9092
```

## Run locally without Docker (recommended if virtualization is blocked)

Kafka UI (`:8090`) needs Docker. Without Docker you can still run the full API + Kafka pipeline.

### Option A — Embedded Kafka (easiest: JDK only)

```bash
git pull
./mvnw spring-boot:run -Dspring-boot.run.profiles=embedded
```

Windows:

```bat
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=embedded
```

Then open http://localhost:8080 and post orders to `/api/orders`.

### Option B — Native Kafka broker (real Kafka, still no Docker)

macOS / Linux:

```bash
./scripts/start-kafka-native.sh
./mvnw spring-boot:run
```

Windows (PowerShell):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-kafka-native.ps1
.\mvnw.cmd spring-boot:run
```

Watch topics from the terminal (Kafka UI alternative):

```bash
# after native Kafka start, the script prints the exact consumer command
# example:
.kafka/kafka_2.13-3.7.2/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic order-events --from-beginning
```

Stop native Kafka:

```bash
./scripts/stop-kafka-native.sh
# Windows: powershell -File .\scripts\stop-kafka-native.ps1
```

## Run locally with Docker (Kafka UI available)

> Requires Docker Desktop with virtualization enabled (Hyper-V / WSL2 / VT-x / AMD-V).
> If Docker Desktop says virtualization wasn’t detected, use the no-Docker options above.
> `localhost` only works on **your own computer**.

```bash
git clone https://github.com/starlord2i/order-processing.git
cd order-processing
git checkout cursor/spring-boot-order-processing-5867

./scripts/start-infra.sh          # Windows: scripts\start-infra.cmd
./mvnw spring-boot:run
```

| Service   | URL / Port              |
|-----------|-------------------------|
| App API   | http://localhost:8080   |
| Health    | http://localhost:8080/actuator/health |
| Kafka     | `localhost:9092`        |
| Kafka UI  | http://localhost:8090 (Docker only) |

Optional: disable simulated downstream failures for a clean happy-path:

```bash
# macOS / Linux
DOWNSTREAM_FAILURE_RATE=0 ./mvnw spring-boot:run

# Windows PowerShell
$env:DOWNSTREAM_FAILURE_RATE=0; .\mvnw.cmd spring-boot:run
```

Stop Docker infrastructure:

```bash
docker compose down -v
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
./mvnw clean verify
```
