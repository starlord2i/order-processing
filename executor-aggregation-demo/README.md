# Executor Aggregation Demo

Standalone Spring Boot lab (independent of the order-processing service) that fans out to **three simulated slow downstream services** using a custom `ThreadPoolExecutor`, then aggregates the results.

## Why this exists

Learn and debug how a bounded pool behaves in a microservice aggregator:

1. Core threads are created first
2. Extra work goes into a bounded queue
3. Pool grows up to `maxPoolSize` only when the queue is full
4. Further submissions hit the rejection policy
5. Graceful `shutdown()` + `awaitTermination()` on Spring context close

## Run on your laptop

### What you need

| Tool | Version | Notes |
|------|---------|--------|
| **JDK** | **17+** (21 recommended) | Only hard requirement |
| **Maven** | optional | Project includes `./mvnw` (Maven Wrapper) |
| IDE | Cursor / IntelliJ / VS Code | Optional; for debugging |

No Docker, Kafka, or database required for this demo.

### 1) Install JDK

**macOS (Homebrew):**
```bash
brew install openjdk@21
echo 'export PATH="$(brew --prefix openjdk@21)/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
java -version
```

**Windows (winget):**
```powershell
winget install EclipseAdoptium.Temurin.21.JDK
# Restart the terminal, then:
java -version
```

**Ubuntu / Debian:**
```bash
sudo apt update
sudo apt install -y openjdk-21-jdk
java -version
```

**Any OS (SDKMAN):**
```bash
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"
sdk install java 21.0.2-tem
java -version
```

### 2) Get the code

```bash
git clone https://github.com/starlord2i/order-processing.git
cd order-processing
git checkout cursor/executor-service-aggregation-b924
cd executor-aggregation-demo
```

Or open the `executor-aggregation-demo` folder directly in Cursor if you already have the repo.

### 3) Run

```bash
chmod +x mvnw          # macOS / Linux once
./mvnw spring-boot:run
```

Windows:
```powershell
.\mvnw.cmd spring-boot:run
```

Open in a browser: **http://localhost:8081/**  
API base: **http://localhost:8081/api/aggregate**

### 4) Quick checks

```bash
curl -s http://localhost:8081/actuator/health
curl -s -X POST http://localhost:8081/api/aggregate \
  -H "Content-Type: application/json" \
  -d "{\"productId\":\"SKU-42\"}"
```

### Run from Cursor / IntelliJ

1. Open folder `executor-aggregation-demo` (or the repo root).
2. Wait for JDK 17+ to be detected (set `JAVA_HOME` if needed).
3. Run/Debug `com.example.executorlab.ExecutorAggregationApplication`.
4. Set breakpoints on lines marked `BREAKPOINT #...`.

### Aggregate (happy path)

```bash
curl -s -X POST http://localhost:8081/api/aggregate \
  -H 'Content-Type: application/json' \
  -d '{"productId":"SKU-42"}' | jq
```

Wall-clock time should be ~max(pricing, inventory, shipping) delays (~1000 ms), not the sum — proof the three calls run in parallel on the pool.

### Pool snapshot

```bash
curl -s http://localhost:8081/api/aggregate/pool | jq
```

### Force rejection

Defaults: `core=2`, `max=3`, `queue=2` → roughly **5** tasks can be in-flight before `AbortPolicy` rejects.

```bash
curl -s -X POST 'http://localhost:8081/api/aggregate/saturate?tasks=8&sleepMs=3000' | jq
```

Watch logs for `THREAD REJECTION` and `QUEUE FULL`.

## Configuration

`src/main/resources/application.yml`:

| Property | Default | Meaning |
|----------|---------|---------|
| `app.executor.core-pool-size` | 2 | Always-alive workers |
| `app.executor.max-pool-size` | 3 | Hard cap |
| `app.executor.queue-capacity` | 2 | Bounded queue |
| `app.executor.rejection-policy` | `ABORT` | `ABORT` / `CALLER_RUNS` / `DISCARD` / `DISCARD_OLDEST` |
| `app.executor.shutdown-await-seconds` | 10 | Graceful drain on stop |
| `app.downstream.*-delay-ms` | 600–1000 | Simulated downstream latency |

## Package map

| Package | Role |
|---------|------|
| `executor` | `ObservableThreadPoolExecutor`, logging queue / thread factory / rejection handler |
| `config` | Pool bean + `@PreDestroy` shutdown |
| `client` | Three fake slow downstream calls |
| `service` | Submit `Callable`s, `Future.get`, aggregate |
| `api` | REST controller |

## Step-by-step debugging guide (Cursor)

### Setup

1. Open folder `executor-aggregation-demo` in Cursor.
2. Set breakpoints on the lines marked `BREAKPOINT #...` in code (or use the table below).
3. Start **Debug** on `ExecutorAggregationApplication`.
4. Call `POST /api/aggregate` from a second terminal.

### Breakpoint map

| # | File | Where | What you will see |
|---|------|-------|-------------------|
| 1 | `AggregationController.aggregate` | first line of method | Caller is `http-nio-8081-exec-*` |
| 2 | `DownstreamAggregationService.aggregate` | `executor.submit(task)` loop | Three submissions from the HTTP thread |
| 3 | `ObservableThreadPoolExecutor.execute` | log before `super.execute` | `TASK SUBMISSION` — still on HTTP thread; inspect `getPoolSize()` / `getQueue().size()` |
| 4 | `LoggingThreadFactory.newThread` | log line | Fires when pool creates `downstream-pool-1`, then `-2`, … |
| 5 | `LoggingBlockingQueue.offer` | after `super.offer` | Fires when core threads are busy and work is queued |
| 6 | `ObservableThreadPoolExecutor.beforeExecute` | log line | Switches to worker thread name `downstream-pool-*` |
| 7 | Named `Callable.call` in `DownstreamAggregationService` | `CALLABLE ENTER` | Business work on a pool thread |
| 8 | `SimulatedDownstreamClient.invoke` | `DOWNSTREAM CALL START` | Which service + thread |
| 9 | `ObservableThreadPoolExecutor.afterExecute` | success log | Worker finishing; queue draining |
| 10 | `LoggingRejectedExecutionHandler.rejectedExecution` | first log line | Only when saturating — use `/saturate` |

### Suggested step-through session

1. Restart the app so `poolSize=0`.
2. Break on #3 (`execute`). Step Into `super.execute`.
3. First two submits → hit #4 (thread creation) because `corePoolSize=2`. Queue stays empty.
4. Third submit → often #5 (queue) or a third worker if the queue is already full and `max=3`.
5. Resume; hit #6/#7 on workers — use the **Threads** panel to see `http-nio-*` blocked on `Future.get` while `downstream-pool-*` run.
6. For rejection: set breakpoint #10, call `POST /api/aggregate/saturate?tasks=8&sleepMs=5000`, step through the handler, then watch `AbortPolicy` throw `RejectedExecutionException`.

### What to watch in the debugger

- **Threads** view: one HTTP thread waiting, up to 3 `downstream-pool-*` runnable/timed-waiting
- **Variables** on `ObservableThreadPoolExecutor`: `activeCount`, queue size
- **Logs**: every phase prints `Thread.currentThread().getName()`

## Tests

```bash
cd executor-aggregation-demo
mvn test
```
