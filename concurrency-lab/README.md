# Concurrency Lab

Standalone Spring Boot 3 / Java 17 app for learning **ExecutorService**, Spring **`@Async`**, and **`CompletableFuture`**.

This is **not** the order-processing service. It has its own `pom.xml`, port **8081**, and no Kafka. This workspace is the `order-processing` GitHub repository, so the lab lives in the `concurrency-lab/` folder until you copy or subtree-split it into its own repo.

## Run

```bash
cd concurrency-lab
mvn spring-boot:run
```

Open http://localhost:8081/lab

```bash
mvn -f concurrency-lab/pom.xml test
```

Optional slower delays (easier to read logs):

```bash
LAB_DELAY_MS=400 mvn -f concurrency-lab/pom.xml spring-boot:run
```

Watch the log column `[thread]`. HTTP work is `http-nio-8081-exec-*`. Pools are `fixed-*`, `async-*`, `cf-*`, `tiny-worker`.

## Debug in the IDE

Open **this folder** (`concurrency-lab/`) as the project, not the parent `order-processing` repo. The parent POM is a different Spring Boot app; the Java language server will bind to the wrong `main` if you debug from there.

`LAB_DELAY_MS=400` is set in the run configs so you have time to step.

Good first breakpoints:

| File | Why |
|---|---|
| `async/AsyncMailService.java` (`sendAndReport`) | Land on an `async-*` worker, not the HTTP thread |
| `async/AsyncSelfInvocationTrap.java` (`taggedThread`) | Compare `this.` (HTTP thread) vs proxy (`async-*`) |
| `completable/CompletableFutureLab.java` (`payment` / `parallel`) | See `cf-*` threads and `thenCombine` |
| `executor/ExecutorServiceLab.java` (`submitAndGet`) | `Future.get()` blocks the caller |

In the debugger Threads view, switch from `http-nio-8081-exec-*` to `async-*` / `cf-*` / `fixed-*`. Stepping over `join()` on the HTTP thread does **not** step into the worker — put the breakpoint *inside* the `@Async` / `supplyAsync` body.

### Cursor / VS Code

1. Install the **Extension Pack for Java** (`vscjava.vscode-java-pack`) when prompted.
2. **File → Open Folder** → `concurrency-lab` (or open `concurrency-lab.code-workspace` from the parent repo).
3. Wait until Java Projects shows Maven project `concurrency-lab`.
4. Set breakpoints, then Run and Debug → **Debug Concurrency Lab** (F5).
5. Call `http://localhost:8081/lab/async/future?orderId=ORD-1` (or another `/lab/...` URL). Execution stops on the worker thread.

To debug a test: open e.g. `CompletableFutureLabTest.java` → gutter **Debug Test**.

Attach to a Maven process instead:

```bash
cd concurrency-lab
mvn -Pdebug spring-boot:run
```

Then Run and Debug → **Attach Concurrency Lab (port 5005)**.

### IntelliJ IDEA

1. **File → Open** → select `concurrency-lab/pom.xml` → **Open as Project**.
2. Trust the project, wait for Maven import.
3. Use the shared run config **ConcurrencyLabApplication** (Debug, not Run), or right-click `ConcurrencyLabApplication.java` → **Debug**.
4. Hit a `/lab` endpoint while paused on a breakpoint.

JUnit: open a `*Test` class → **Debug 'ClassName'**.

### If the debugger never hits `@Async`

The call is going through `this` (no Spring proxy) or you attached to order-processing on port 8080. Confirm the console shows `concurrency-lab` and port **8081**, and that the call is from `LabController` into `AsyncMailService`, not `AsyncSelfInvocationTrap.brokenSelfInvoke()`.

## Mental model

```
Caller thread (HTTP or test)
        │
        │  submit / @Async proxy / supplyAsync(executor)
        ▼
   Thread pool
        │
        ▼
   Task body (blocking I/O in this lab = Thread.sleep)
        │
        ▼
   Future / CompletableFuture completed
```

All three APIs are ways to **hand work to a pool** and optionally **wait or chain** afterwards. They differ in who submits, what you get back, and how errors surface.

| | ExecutorService | `@Async` | CompletableFuture |
|---|---|---|---|
| Who submits | You call `submit` / `execute` | Spring AOP proxy | `supplyAsync` / `runAsync` |
| Return type | `Future<T>` | `void` or `CompletableFuture<T>` | `CompletableFuture<T>` |
| Composition | Almost none (`get` only) | Only if you return a CF and chain it | `thenApply`, `thenCompose`, `thenCombine`, `allOf` |
| Default pool | The pool you created | `asyncExecutor` bean (this app) | **`ForkJoinPool.commonPool()`** if you omit the executor |
| Typical mistake | Blocking `get()` on an HTTP thread with no timeout | `this.asyncMethod()` (proxy skipped) | Blocking I/O on the common ForkJoin pool |

## 1. ExecutorService

JDK pool. You create it, you submit `Runnable`/`Callable`, you shut it down.

This app defines:

- `fixedExecutor` — 3 threads, unbounded queue (`Executors.newFixedThreadPool(3)`).
- `tinyExecutor` — 1 thread, queue of 1, `AbortPolicy` (third task is rejected).

Try:

```bash
curl -s localhost:8081/lab/executor/submit | jq
curl -s localhost:8081/lab/executor/invoke-all | jq
curl -s localhost:8081/lab/executor/timeout | jq
curl -s localhost:8081/lab/executor/rejection | jq
```

What to notice:

- **`submit` + `get()`**: the HTTP thread still waits. Offloading does not automatically make the request non-blocking.
- **`invokeAll`**: three tasks ≈ one delay on a 3-thread pool.
- **`get(timeout)`**: throws `TimeoutException`; the worker is not cancelled unless you `cancel(true)`.
- **Rejection**: a bounded pool + `AbortPolicy` fails fast when saturated. The async pool uses `CallerRunsPolicy` instead (the caller runs the extra task — back-pressure).

Pool sizing in one sentence: **core threads → then queue → then max threads → then rejection policy**.

## 2. Spring `@Async`

`@EnableAsync` wraps beans in a proxy. A call from **another bean** to an `@Async` method becomes: “submit this method to `asyncExecutor` and return.”

Rules:

1. Method must be `public`.
2. Call must go through the Spring proxy (`this.foo()` does not).
3. Prefer returning `CompletableFuture` so the caller can wait or recover.
4. `void` + exception → only `AsyncUncaughtExceptionHandler` (see `ExecutorConfig`). Easy to miss.

Try:

```bash
curl -s localhost:8081/lab/async/fire-and-forget?orderId=ORD-1 | jq
curl -s localhost:8081/lab/async/future?orderId=ORD-1 | jq
curl -s localhost:8081/lab/async/self-invocation | jq
curl -s localhost:8081/lab/async/fail-quietly | jq
```

`fire-and-forget` should return in a few milliseconds with `sentCountMayStillBeZero` often `0`. `future` waits until `async-*` finishes. `self-invocation` shows `this.taggedThread()` on the HTTP thread vs a controller call on `async-*`.

`@Async` is **not** a different concurrency runtime. It is ExecutorService plus a proxy.

## 3. CompletableFuture

A `Future` you can **chain**. Each stage is a callback scheduled on an executor (or on the thread that just completed the previous stage).

Important operators:

| Operator | Role |
|---|---|
| `supplyAsync(supplier, executor)` | Start async work on **your** pool |
| `thenApply` | Map `T → U`. Runs on the completing thread, **or on the caller** if the future is already done |
| `thenApplyAsync(..., executor)` | Map, but hop onto that executor |
| `thenCompose` | FlatMap: `T → CompletableFuture<U>` (dependent async call) |
| `thenCombine` | Wait for two independent futures, then combine values |
| `allOf` | Wait for many futures; result is `Void` — `join()` each child |
| `exceptionally` | Recover from failure |
| `handle` | See `(value, throwable)` together |
| `orTimeout` | Fail the future after a deadline (task may still run) |
| `join()` | Block the **current** thread (unchecked `CompletionException`) |
| `get()` | Same, but checked `ExecutionException` |

Try:

```bash
curl -s localhost:8081/lab/cf/sequential?orderId=ORD-1 | jq
curl -s localhost:8081/lab/cf/parallel?orderId=ORD-1 | jq
curl -s localhost:8081/lab/cf/compose?orderId=ORD-1 | jq
curl -s localhost:8081/lab/cf/hops | jq
curl -s localhost:8081/lab/cf/all-of?orderId=ORD-1 | jq
curl -s localhost:8081/lab/cf/errors | jq
curl -s localhost:8081/lab/cf/timeout | jq
curl -s localhost:8081/lab/cf/pools | jq
```

Sequential elapsed time ≈ `3 × lab.delay-ms`. Parallel ≈ `1 × lab.delay-ms`. That is the whole point of starting independent futures **before** combining them.

`GET /lab/cf/pools` shows `ForkJoinPool.commonPool-worker-*` vs `cf-*`. Use a dedicated pool for blocking I/O.

## Suggested reading order

1. `/lab/executor/submit` then `/lab/executor/invoke-all`
2. `/lab/async/future` then `/lab/async/self-invocation`
3. `/lab/cf/sequential` vs `/lab/cf/parallel`
4. `/lab/cf/hops` and `/lab/cf/errors`

## Extract to its own GitHub repository

This Cloud Agent can only push to `order-processing`. To make a real separate repo:

```bash
# from a copy of this folder
cd concurrency-lab
git init
git add .
git commit -m "Add ExecutorService, @Async, and CompletableFuture lab"
# create github.com/<you>/concurrency-lab in the browser, then:
git remote add origin git@github.com:<you>/concurrency-lab.git
git push -u origin main
```

Or from the parent git history: `git subtree split -P concurrency-lab -b concurrency-lab-only`.
