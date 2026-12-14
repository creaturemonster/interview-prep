# Payment Transaction Review — Interview Practice (Live Code Review)

A small Spring Boot transaction API for a payment gateway, used as a **live code review**: the
candidate imports a runnable project into their own IDE, reviews it out loud as if it were a
colleague's pull request, fixes the worst problem in code, then discusses how to extend it and how it
behaves under load. About 60 minutes: 5 to 10 of introduction, 45 on the task, 10 for questions.

This is the format payments companies use for senior backend roles instead of an algorithm round.
The code is our own and is not any company's interview exercise. It contains far more problems than
anyone can cover in the time, on purpose: the round rewards **ranking**, not a long list.

## Tech Stack

- **Java 25**
- **Spring Boot 3.5.11**
- **Gradle** (the wrapper is included)
- **Spring Security** OAuth2 resource server (JWT)
- **Spring Data JPA**, **Flyway**, **H2** in memory
- **Spring Kafka** (a broker is optional)

## Getting Started

### Prerequisites

- JDK 25. The build pins Java 25 with a toolchain and does not download it
- An IDE with Gradle support (IntelliJ IDEA recommended)
- Docker, only if you want a Kafka broker

### Run the Application

```bash
./gradlew build      # compiles and runs the tests
./gradlew bootRun    # starts the app on http://localhost:8081
```

The database is created by Flyway at start-up with a few rows of test data. Restart the app to reset
it.

### Kafka (optional)

```bash
docker compose up -d
```

Without a broker the app still starts and answers, and each write waits about two seconds for the
broker before it gives up.

### Call the API

[`requests.http`](requests.http) has ready-made requests and tokens (IntelliJ HTTP client, or copy
them into curl). The API expects a JWT bearer token with these claims:

| Claim | Example |
|---|---|
| `sub` | `merchant-a-api` |
| `merchant_id` | `merchant-a` |
| `scope` | `transactions:read transactions:write` |

`python3 scripts/mint-token.py <merchant_id> [scope ...]` makes more tokens.

---

## The Brief

> A colleague has opened a pull request that adds the first version of the transaction API for a
> payment gateway. Merchants call it to create a card transaction, capture it, refund it or void it.
> The service publishes an event to Kafka on every change and listens for settlement messages from
> the acquirer.
>
> You are the reviewer. The team wants to take this to production.
>
> 1. Review the code as you would review a real pull request. Say what you find, most serious first.
> 2. Fix what you are asked to fix.
> 3. Discuss how you would extend it and how it behaves under load.

If you are practising as the candidate, stop here, set a timer for 20 minutes and write your ranked
list before you open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). That file is the answer key.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task that has
code (Tasks 2 to 6). They stay out of `./gradlew test` so they don't give the answers away. Do the
review and write your own tests first, then:

```bash
./gradlew test -Pcheck=5      # the checks for Task 5 (2, 3, 4 and 6 for the others)
./gradlew test -Pcheck=all    # every check
```

The checks call the API over HTTP with tokens like the ones in `requests.http`, and call
`SettlementListener.onSettlement(String)` directly for Task 6. No Kafka broker is needed. They allow
for more than one good design (any 4xx where the task leaves the code open, minor units or decimals
for money), and pin only what has one right answer. The endpoints, fields and status codes they rely
on are listed under "What the Checks Expect" in [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md#what-the-checks-expect).

## Solution

`git checkout solutions/payment-transaction-review` then `./gradlew test`. Read
[`SOLUTION.md`](SOLUTION.md) on that branch after your own attempt: the ranked review for Task 1, what
was built for Tasks 2 to 6 and why, the interpretations it chose, and model answers for Tasks 7 to 10.

Reset to the skeleton: `git checkout main -- java/payment-transaction-review`.

---

## Fix Pass on This Fork (branch fix/payment-review-defects)

This fork carries a completed fix pass over all 36 planted defects, done as a review drill:
the defects were ranked and reviewed out loud first, then fixed group by group with tests.
Five commits, grouped by layer, each naming the defect numbers it covers.

### Security and access control
- Endpoints are authenticated by default; read and write scopes are enforced.
- The merchant is taken from the JWT, never from a query parameter or request body, and
  every query is merchant-scoped, so one merchant cannot read or act on another's data.
- The SQL injection in search is gone (derived query, bound parameters).
- The H2 console is off. The JWT secret comes only from the JWT_SECRET environment
  variable or external config: there is no in-repo default, startup fails closed when
  it is missing, and issuer and audience are validated on every token.

### Card data and money
- Card numbers are tokenised before storage; CVVs are never stored, logged, returned in a
  response, or published to Kafka. Responses expose tokens and last fours only.
- Money is BigDecimal end to end, never double.
- Refunds must be greater than zero and no more than the captured amount; a partial refund
  leaves the transaction PARTIALLY_REFUNDED instead of REFUNDED.

### State, concurrency, and idempotency
- State transitions live in the entity: capture is capped at the authorised amount, void
  only works on authorised transactions, and illegal transitions are rejected.
- Optimistic locking prevents the read-check-write race on refunds; a concurrent double
  refund produces exactly one winner (covered by a test).
- Idempotency is stored in the database for create and refund, replacing the broken
  in-memory retry map: a replay returns the original result and a conflicting reuse of a
  key returns 409.

### Events and settlement
- Database writes and Kafka publishing are atomic through a transactional outbox; events
  are keyed, typed, and serialised with a shared ObjectMapper.
- The settlement listener is idempotent, and failures are thrown to a bounded retry and
  dead letter handler instead of being swallowed.

### API shape and code quality
- Create returns 201, void is a POST, request and response records replace the entity as
  the API body, bean validation is on, and errors use structured problem responses instead
  of 500s for client mistakes.
- Lists are paged and filtered in the database (no full-table load with in-memory
  filtering), open-in-view is off, the status enum is stored as a STRING, and the schema
  carries real constraints.
- Constructor injection replaces field injection, a Clock is injected for timestamps, the
  fees are configuration (app.fee) with per-merchant, per-currency, and combined
  merchant-and-currency overrides, and domain exceptions replace generic ones.

### Tests
34 tests, all passing: domain state-rule tests, MockMvc integration tests (401 without a
token, wrong issuer or audience rejected, cross-merchant 404, read-only token forbidden
from refunds, SQL injection returning nothing, idempotency replay and conflict,
concurrent double refund, no card data or CVV column, legacy /create and ?amount=
refund forms rejected), fee override tests, settlement listener tests, a fail-closed
JWT configuration test, and a context test. The original skeleton shipped 4 tests, one
of them disabled.

### Follow-up pass, Dec 14, 2026: the four partial items are now fixed in full
An earlier version of this section listed defects 16, 27, 31, and 33 as deliberately
partial so the official exercise checks would keep working. That constraint was lifted,
and all four are now completed; the official checks are no longer guaranteed to pass
against this branch.
- Defect 16: the in-repo JWT default is gone. The secret comes only from the
  JWT_SECRET environment variable or external config, startup fails closed when it is
  missing or blank, and the decoder validates issuer and audience as well as the
  signature. Tests supply a test-only secret through test properties.
- Defect 27: the V2 seed rows are out of the production Flyway path. They live in
  db/devdata and are applied only under the dev profile; production runs db/migration
  only. Tests seed their own data and use the ids returned, never migration rows.
- Defect 31: the legacy shapes are removed. Create is POST /api/v1/transactions
  returning 201 with a JSON body, and refund is POST /{id}/refund with the amount in a
  validated JSON body. The /create path and the ?amount= form no longer work, and
  unknown routes return 404 (wrong method 405) instead of 500.
- Defect 33: fees support overrides. FeeConfig resolves a merchant-and-currency
  override first, then a per-merchant or per-currency override, then the default
  app.fee.rate and app.fee.fixed. Tests prove each override level and the default.

Build note: `./gradlew build` remains the canonical build. In the sandbox where this pass
was made, the Gradle daemon could not run, so the suite was executed through a Maven
harness mirroring build.gradle (Spring Boot 3.5.11, Java 25) with identical results.
