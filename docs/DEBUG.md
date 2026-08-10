# Debug microservices in your IDE

## Recommended (Cursor / VS Code)

1. Start Kafka: `./scripts/start-kafka-native.sh` or `docker compose up -d kafka`
2. Start `payment-inventory-service` and `order-processor-service` (Run configs or `./scripts/start-microservices.sh`)
3. In IDE, debug **Debug Order Service**
4. Breakpoints:
   - `order-service` → `OrderController`, `OrderService`, `PaymentInventoryClient`
   - `payment-inventory-service` → `PaymentInventoryService`
   - `order-processor-service` → `OrderEventListener`
5. Trigger:

```bash
curl -X POST http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"orderId":"ORD-DEBUG-1","customerId":"CUST-1","item":"widget","amount":19.99}'
```

## Remote attach

```bash
./mvnw -pl order-service spring-boot:run \
  -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005"
```

Then use **Attach to Remote Debug (localhost:5005)**.
