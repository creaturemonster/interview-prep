# Delivery Food System — Interview Practice (Code Review & Refactoring)

A Spring Boot order processing system designed as a **live coding interview practice repository**. Unlike the Bookstore and Todo API projects (which have CRUD gaps to fill), this project is a **code review and refactoring challenge** — the candidate reviews existing code, identifies code smells, proposes improvements, and implements the most important ones.

The codebase is intentionally messy with **architectural issues, tight coupling, missing patterns, and unused infrastructure** — giving interviewers realistic scenarios to test a candidate's ability to read, critique, and improve existing code.

> Originally sourced from [ensiehrahbar/delivery-food-system](https://github.com/ensiehrahbar/delivery-food-system).

## Tech Stack

- **Java 21**
- **Spring Boot 3.4.1**
- **Spring Data MongoDB**
- **Spring Kafka** (Redpanda)
- **Docker Compose** (MongoDB + Redpanda)
- **Maven**
- **Lombok**

## Getting Started

### Prerequisites

- Java 21+
- Docker & Docker Compose
- Maven 3.9+

### Start Infrastructure

```bash
docker-compose up -d
```

This starts:
- **MongoDB** on port `27017`
- **Redpanda** (Kafka-compatible) on port `9092`
- **Redpanda Console** on port `8090`

### Run the Application

```bash
./mvnw spring-boot:run
```

The app starts on **http://localhost:8080**.

### Run Tests

```bash
./mvnw clean test
```

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2 to 8, 10 and 12 for the others)
./mvnw test -Dcheck=all    # every check
```

Docker must be running: the checks start MongoDB with Testcontainers and Kafka in memory, and point
your app at them. They test what the app does over HTTP, in MongoDB and on Kafka, not how your
classes are arranged, so any clean refactor passes (Tasks 1, 2 and 5 also read your code: they find
`OrderRequest` and your `@Document` classes wherever they live). Tasks 9 and 11 have no checks. Task 6
adds `GET /order/{orderId}`, which the later checks use to read an order back. The full list is
under "What the checks expect" at the end of [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

## Solution

`git checkout solutions/delivery-food-system` then `./mvnw test` (Docker running). `SOLUTION.md`
there has the ranked review findings, the interpretations and the answers to the discussion
questions.

Reset to the skeleton: `git checkout main -- java/delivery-food-system`.

## Domain

A developer created an order processing system where users can place orders, and the system processes them by applying discounts, generating invoices, and dispatching events. When the order is processed, it is marked as processed. If the order value is above 100 EUR, the application applies a 10% discount.

### Order API
- `GET  /order/hello`  — Health check
- `POST /order`        — Place an order

### Example Endpoints (reference implementations)
- `GET /test/mongo` — Test MongoDB integration
- `GET /test/kafka` — Test Kafka integration

## Project Structure

```
src/main/java/
├── com/foodtakeway/          ← Main code (focus here)
│   ├── DeliveryFoodSystemApplication.java
│   ├── Order.java                ← Entity (many issues)
│   ├── OrderApi.java             ← Controller + nested DTO
│   └── OrderService.java         ← Service (in-memory, blocking, tightly coupled)
└── examples/                     ← Reference implementations (MongoDB, Kafka)
    ├── ExampleApi.java
    ├── ExampleKafka.java
    ├── ExampleMongoDB.java
    └── event/
        └── Event.java
```

## Key Code Smells (for interviewer reference)

| Area | Issue |
|------|-------|
| Persistence | Orders stored in `ArrayList` — MongoDB dependency exists but isn't used |
| Coupling | `placeOrder()` synchronously calls `processOrder()` which blocks for 10 seconds |
| Encapsulation | Fields are package-private, no getters/setters, no `@Id` on Order |
| Architecture | No repository pattern, no layered architecture, business logic in service |
| Validation | No input validation on API or domain level |
| Error handling | No exception handling, no global error handler |
| Logging | Uses `System.out.println` instead of SLF4J |
| Event system | Kafka available but not integrated — events only logged to console |
| ID generation | `Random.nextInt(1000)` — collision risk |
| HTTP responses | Returns 200 for creation (should be 201), generic string responses |
| Code organization | `OrderRequest` DTO nested inside controller file |
| Testing | Only `contextLoads()` — no business logic tests |

## Sample Requests

### Place an Order
```bash
curl -X POST http://localhost:8080/order \
  -H "Content-Type: application/json" \
  -d '{"userEmail": "john@example.com", "amount": 150.0}'
```

**Note:** This request will block for ~10 seconds due to the intentional `Thread.sleep(10000)` in `processOrder()`.

## Interview Tasks

See [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) for the full task list organized by level (Junior / Mid / Senior).

## Tips for Interviewers

- Let candidates **explore the codebase for 10 minutes** before starting
- The `examples/` package shows how MongoDB and Kafka work — candidates can reference it
- Encourage candidates to **talk through what they see** before coding
- If a change would take too long, a **TODO comment** is sufficient
- Focus on **thought process and prioritization** as much as implementation

## Fix Pass (2026-12-14, branch `fix/delivery-food-system`)

All 12 interview tasks were implemented in a layered refactor. The app is now
organised as `controller` / `service` / `repository` / `dto` / `event` /
`domain` packages under `com.foodtakeway`, with `OrderService` and
`OrderEventPublisher` interfaces and constructor injection throughout (T11).

- **T1** `domain/Order`: all fields private (Lombok `@Data`), `@Id` on `orderId`.
- **T2** SLF4J via `@Slf4j` in controller, service, publisher and listener; no
  `System.out` left in `com.foodtakeway`.
- **T3** `OrderRequest` carries `@NotBlank userEmail` and `@NotNull @Positive
  amount`; `spring-boot-starter-validation` was added and a
  `@RestControllerAdvice` returns `400` with a body naming each invalid field
  (`userEmail`, `amount`). Malformed JSON also returns `400`.
- **T4** `POST /order` returns `201` with JSON `{orderId, amount, status}`;
  `GET /order/hello` is removed.
- **T5** `OrderRequest` is a public top-level class in its own file in
  `com.foodtakeway.dto`, with private fields and getters; `OrderResponse` sits
  next to it.
- **T6** `OrderRepository extends MongoRepository<Order, String>` replaces the
  in-memory list; `GET /order/{orderId}` returns the same JSON as the POST, or
  `404` for an unknown id.
- **T7** Order ids are `"ORD-" + UUID.randomUUID()`; no `Random` anywhere.
- **T8** `DiscountService` holds the rule, configured by
  `order.discount.threshold` (100) and `order.discount.percentage` (10) in
  `application.yaml`: 150 -> 135, 100.5 -> 90.45, 100 and 40 unchanged.
- **T9** Own tests: `DiscountServiceTest` (4), `OrderServiceImplTest` (5,
  Mockito-mocked repository/publisher) and `OrderRequestValidationTest` (3).
- **T10/T12** Placing an order only saves it (status `PLACED`) and publishes an
  `OrderPlacedEvent` JSON object to Kafka topic `order-placed`, so the POST
  returns immediately. `OrderProcessingListener` consumes the event, applies
  the discount, runs the long-running step, saves the order as `PROCESSED`
  and publishes an `OrderProcessedEvent` JSON object to `order-processed`.
  Processing is idempotent: an already-processed order is skipped.
  Failure handling (discussed, not implemented): a production version would
  add consumer retries with backoff and a dead-letter topic for poison
  events, plus an outbox so the MongoDB save and the placed event cannot
  diverge.

### Verification

- Baseline on `main`: `./mvnw test` equivalent — 1 test (`contextLoads`)
  passed.
- After the fix pass: full test suite — **13 tests run, 0 failures**
  (12 new unit tests + `contextLoads`).
- Official checks (`./mvnw test -Dcheck=N`): **Task 2 passed (2/2)** — it is
  source-only. The other checks start the app against a Testcontainers
  MongoDB and **could not run in this environment**: this machine has no
  Docker (`docker: command not found`; Testcontainers reports "Could not
  find a valid Docker environment", `/var/run/docker.sock` missing — Task 1
  attempted, 4 errors, all from the missing Docker environment, before any
  assertion ran). They remain the first thing to run where Docker is
  available.
- Build notes: tests were run with JDK 21 (the project's target; the Boot
  3.4.1 Lombok does not run on JDK 25) and system Maven 3.9.11 (the wrapper's
  Maven 3.9.6 download is blocked here), with dependencies seeded into the
  local repository by curl because Java HTTP through the egress proxy fails.
  Surefire gets `-Djdk.attach.allowAttachSelf=true` so Mockito/Byte Buddy can
  self-attach on JDK 21+.
