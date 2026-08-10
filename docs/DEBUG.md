# Debug (step-through in IDE)

## Best option: launch debug from your IDE (local)

This is the only way to get true line-by-line stepping in **your** IDE.

1. Pull latest and open this repo in Cursor / VS Code / IntelliJ
2. Install the **Extension Pack for Java** (Cursor/VS Code) if needed
3. Set breakpoints, for example:
   - `OrderController.createOrder`
   - `OrderService.processOrder`
   - `PaymentInventoryClientImpl.authorizeAndReserve`
   - `OrderEventPublisher.publishOrderCreated`
   - `OrderEventListener.onOrderEvent`
4. Run configuration: **Debug Order Processing (Embedded Kafka)**
   - Cursor/VS Code: Run and Debug → choose that config → green play
   - IntelliJ: Run → Edit Configurations → Application → main class `com.example.orderprocessing.OrderProcessingApplication`, VM options `-Dspring.profiles.active=embedded`
5. Trigger a request:

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d "{\"orderId\":\"ORD-DEBUG-1\",\"customerId\":\"CUST-1\",\"item\":\"widget\",\"amount\":19.99}"
```

6. Your IDE will pause on breakpoints; use Step Over / Step Into / Step Out.

## Alternative: remote attach

Start the app with the debug agent:

```bash
./scripts/start-debug.sh
```

Then in the IDE use **Attach to Remote Debug (localhost:5005)**.

> Remote attach only works if the JVM is on the same machine as your IDE (or you have a port tunnel to `:5005`).
