# Order API — Live Coding Practice

Build a small food-ordering REST API in Spring Boot, one story at a time: create and read an order,
then list, update and cancel, then validation with proper error bodies, then idempotent retries and
per-customer rate limiting. Delivery Hero candidates have reported being asked to "implement 2 REST
APIs" and "implement a CRUD API" in their live rounds, followed by production questions about
retries and abusive clients. This exercise covers that whole path: HTTP status codes, a server-side
computed total, Bean Validation, RFC 9457 `ProblemDetail`, an `Idempotency-Key` that survives
concurrent retries, and a `Retry-After` header.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Time box: **45 minutes**, as in the interview.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same five tasks, step by step: the code,
  the tests, the output you should see and why. About two hours.

## Tech Stack

- **Java 25**, **Spring Boot 4.0.2** (Web MVC, Bean Validation), Maven wrapper
- **JUnit 5, AssertJ, MockMvc** (`@SpringBootTest` + `@AutoConfigureMockMvc`) plus plain unit tests
- No database: an in-memory `ConcurrentHashMap` store is enough

## Getting Started

- JDK 25+
- `./mvnw spring-boot:run` starts the app on http://localhost:8080. Every endpoint answers
  `501 Not Implemented` until you build it.
- `./mvnw test`. The first real test is `@Disabled("story 1: remove this line to begin")`.

```bash
curl -i -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 5f1c2a' \
  -d '{"customerId":"c-1","restaurantId":"r-42",
       "items":[{"name":"Margherita","quantity":2,"priceCents":950}]}'
```

The skeleton gives you the application class, the controller with every endpoint mapped, an empty
`OrderService`, the request/response records, a `Clock` bean and an empty `RateLimiter`. Change
any of it.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2 to 5 for the others)
./mvnw test -Dcheck=all    # every check
```

Most checks send HTTP requests to the endpoints the controller already maps; a few call
`OrderService`, `Placement` and `RateLimiter` as the skeleton declares them. Where a task lets you
choose (a `201` or `200` replay, `422` or `409`), the checks expect the solution's choice. The list
is under "What the checks expect" at the end of [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer. Talk through the design first, then write the tests.

## Solution

`git checkout solutions/order-api` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/order-api`.

## Fix Pass (branch `fix/order-api`, Dec 14, 2026)

All five tasks implemented independently of the solutions branch, with own tests
written alongside (`OrderApiTest` enabled and extended, plus `OrderServiceTest` and
`RateLimiterTest`). Final counts: own suite `./mvnw test` — **16 tests, 0 failures**;
official checks `./mvnw test -Dcheck=all` — **61 tests, 0 failures** (also run per
task: 1 → 9/9, 2 → 14/14, 3 → 14/14, 4 → 12/12, 5 → 12/12).

- **Task 1 — Create and read:** `OrderService` backed by a `ConcurrentHashMap`;
  `POST /orders` answers 201 with a `Location` header; the total is computed
  server-side with `Math.multiplyExact`/`addExact`, so an overflowing total throws
  instead of wrapping; `createdAt` comes from the injected `Clock`; stored items are
  immutable defensive copies. Unknown ids are 404.
- **Task 2 — List, update, cancel:** per-customer paging (newest first, same-instant
  tie broken by ascending id, long offset maths so a huge page is empty, not an
  overflow); `PUT` replaces items and recomputes, keeping identity and `createdAt`.
  Cancel is `POST /orders/{id}/cancel` (a cancelled order still exists, so it is an
  action, not a DELETE); cancelling again returns 200 with the same order. Update
  and cancel both go through `computeIfPresent`, so a racing update either lands
  before the cancel or gets 409 — it never changes a cancelled order.
- **Task 3 — Validation and error bodies:** Bean Validation on both request bodies
  (not-blank ids/names, non-empty items with `@NotNull` elements, quantity 1–50,
  priceCents positive and ≤ 1,000,000, missing numbers are errors) and on the list
  parameters. One `@RestControllerAdvice` extending `ResponseEntityExceptionHandler`
  returns every error as an RFC 9457 `ProblemDetail`; 400s carry an `errors` object
  keyed by field path (`items[0].quantity`) or parameter name (`size`,
  `idempotencyKey`), and 404s carry the request path as `instance`. A Jackson
  coercion rule (`Float → Integer` = Fail) makes fractional quantities/prices a 400
  instead of a silent truncation.
- **Task 4 — Idempotent retries:** `Idempotency-Key` scoped to the customer, stored
  via `computeIfAbsent` so simultaneous retries create exactly one order and exactly
  one caller sees `replayed=false`. A replay answers 201 with the original order and
  the same `Location`, re-read from the store, so a replay after a cancel returns the
  cancelled order. Same key with a different body is 422; an empty or 256+ character
  key is a 400 naming `idempotencyKey`.
- **Task 5 — Rate limiting:** per-customer token bucket on `POST /orders` only,
  configured by `orders.rate-limit.capacity` / `refill-per-second` and driven by the
  injected `Clock`. Token maths is `BigDecimal`, so `Decision.retryAfter` is exact;
  buckets are synchronized (exactly `capacity` successes under contention) and the
  refill watermark never moves backwards, so a backwards clock mints no tokens.
  Over the limit: 429 `ProblemDetail` with `Retry-After` in whole seconds rounded
  up; rejected requests create no order and reads are not limited.
