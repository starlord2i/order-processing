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
- Docker Desktop (or Docker Engine + Compose) — **required for Kafka + Kafka UI**
- Maven is optional — use the included `./mvnw` wrapper

## Run locally (quick start)

> **Important:** `localhost:8090` / `localhost:8080` only work on **your own computer**.
> They are not available from the cloud agent session. Start Docker + the app locally as shown below.

```bash
# 1. Clone and checkout the branch (on your laptop)
git clone https://github.com/starlord2i/basic-.git
cd basic-
git checkout cursor/spring-boot-order-processing-5867

# 2. Start Docker Desktop, then start Kafka + Kafka UI
./scripts/start-infra.sh          # Windows: scripts\start-infra.cmd
# or: docker compose up -d

# Wait until both containers are healthy (~30s), then check:
docker compose ps
# You should see order-kafka and order-kafka-ui as "running" / "healthy"

# 3. Open Kafka UI in your browser
#    http://localhost:8090

# 4. Start the Spring Boot app
./mvnw spring-boot:run
```

On Windows (PowerShell / CMD):

```bat
docker compose up -d
mvnw.cmd spring-boot:run
```

Optional: disable simulated downstream failures for a clean happy-path:

```bash
# macOS / Linux
DOWNSTREAM_FAILURE_RATE=0 ./mvnw spring-boot:run

# Windows PowerShell
$env:DOWNSTREAM_FAILURE_RATE=0; .\mvnw.cmd spring-boot:run
```

| Service   | URL / Port              |
|-----------|-------------------------|
| App API   | http://localhost:8080   |
| Health    | http://localhost:8080/actuator/health |
| Kafka     | `localhost:9092`        |
| Kafka UI  | http://localhost:8090   |

### If Kafka UI (port 8090) is not running

1. Confirm Docker Desktop is running (whale icon / `docker info` works).
2. From the project root, start (or recreate) the stack:

```bash
docker compose down
docker compose up -d
docker compose ps
docker compose logs kafka-ui
```

3. If port 8090 is already taken:

```bash
# macOS / Linux
lsof -i :8090
# Windows
netstat -ano | findstr 8090
```

4. Open http://localhost:8090 only after `order-kafka-ui` shows as running.

Stop infrastructure:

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
