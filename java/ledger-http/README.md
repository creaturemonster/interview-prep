# Ledger over HTTP — Live Coding Practice

The classic fintech take-home: *"a money transfer app with a REST API, in memory, no Spring, must
handle concurrency"*. This project uses **Javalin**, a small Spring-free HTTP library, so nothing
hides the code you wrote. It is also the natural place to show **Mockito**:
the HTTP handlers are tested against a mocked `Ledger`.

**Do `ledger` first.** This project ships the same `Ledger` skeleton in
`src/main/java/com/amigoscode/ledger`; copy your finished ledger over it (or check out
`solutions/ledger` and copy from there). With the skeleton in place every endpoint
returns 500.

Two ways to work through it (optional):

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Budget one evening.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same four tasks, step by step: the code,
  the tests, the output you should see and why. About two hours.


## Tech Stack

- **Java 21**
- **Javalin 6** with Jackson for JSON
- **JUnit 5, Mockito 5, AssertJ 3**, Maven wrapper
- No Spring, no database

## Getting Started

- JDK 21+
- `./mvnw test`. `appStartsAndStops` is green; the first real test is
  `@Disabled("story 1: remove this line to begin")`.
- Run it: `LedgerApp.main` from the IDE, then `curl -s localhost:7070/accounts/A`

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2, 3 and 4 for the others)
./mvnw test -Dcheck=all    # every check
```

The checks start your app with `new LedgerApp(ledger).javalin()`, on a free port on 127.0.0.1.
Most of them use a mocked `Ledger`, the rest your real one. They expect the JSON fields and status
codes in each task, plus the few names listed under "What the checks expect" in
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

## Fix Pass (2026-12-14, branch `fix/ledger-http`)

Implemented independently from `INTERVIEW_TASKS.md` (no solutions branch used). The skeleton
`Ledger` threw `UnsupportedOperationException` everywhere and `LedgerApp` had no routes.

**Prerequisite — a working `Ledger`** (`com.amigoscode.ledger`): added
`AccountNotFoundException` and `InsufficientFundsException` (both unchecked, constructed from
the account id) and the `TransferReceipt` record. `Ledger` keeps balances and idempotency
receipts in `ConcurrentHashMap`s, mutates balances under one lock (a transfer's debit+credit is
indivisible, no deadlock), and owns every money rule: blank id, non-positive amount, duplicate
account, negative opening balance, same-account transfer, unknown account, insufficient funds.

**Task 1 — Accounts endpoint.** `POST /accounts` → 201 via `ledger.open(id, new
BigDecimal(openingBalance))`; `GET /accounts/{id}` → 200 with the balance rendered by
`toPlainString()`. Money is a JSON string end to end. Duplicate → 400, unknown → 404, malformed
or wrong-shaped body → 400 (never 500), all through `app.exception(...)` mappings registered
once in `javalin()`.

**Task 2 — Transfers endpoint.** `POST /transfers` → 200 via `ledger.transfer(from, to,
amount)`; unknown account → 404, insufficient funds → 422 with the ledger's message in the
error body, bad/missing amount → 400. No money rule lives in the handler: a negative amount is
passed to the ledger, whose `IllegalArgumentException` maps to 400. A missing `from`/`to` is
rejected by the ledger's id check, so it is 400, not an NPE-driven 500.

**Task 3 — Handler tests.** `LedgerAppHandlerTest` (14 tests, `@ExtendWith(MockitoExtension
.class)`, `@Mock Ledger`): stubs what the ledger returns, verifies what handlers pass it,
proves a negative amount reaches the ledger (strict stubs), and proves malformed bodies get
400 with `verifyNoInteractions`. `LedgerAppEndToEndTest` (7 tests) runs the real ledger behind
the real server on a random port with `HttpClient`. `LedgerTest` (6 tests) covers the ledger
rules directly, including 8 racing retries with one key moving money once.

**Task 4 — Idempotent transfers.** A non-blank `Idempotency-Key` header routes to
`ledger.transfer(key, from, to, amount)`: `computeIfAbsent` makes check-then-act atomic, and
only real attempts are remembered — success, or insufficient funds (replayed as 422 with its
reason even after the sender is funded). Validation failures throw unremembered, so a keyed
unknown account is still 404, a bad amount still 400, and a corrected retry with the same key
goes through. A blank header falls back to the plain transfer. In production the key map
belongs in Postgres (same transaction as the transfer, unique constraint on the key) or Redis
(`SET NX` with a TTL, e.g. 24h), not in process memory: a restart or a second instance behind
a load balancer would otherwise forget keys and double-pay.

**Verification, honestly.** This sandbox denies Java loopback TCP outright ("Other TCP
connections is turned off"), so every HTTP-level test — mine and the official checks — errors
at connect time here, with zero assertion failures. Counts in this environment:
`./mvnw test` = 27 tests: `LedgerTest` 6/6 green; the 21 HTTP tests (14 handler + 7
end-to-end) error on the TCP denial. `./mvnw test -Dcheck=all` = 19 checks, 0 failures, 19
connect errors. To verify the behaviour itself, every one of the 19 official-check scenarios
(13 mocked-Ledger + 6 real-Ledger) was replayed through Jetty's in-memory `LocalConnector`
against the real app: **19/19 passed** (status codes, bodies, mock verifications,
`verifyNoInteractions`, idempotent replays). That in-memory harness was sandbox scaffolding
and is not committed; on a machine with loopback TCP, `./mvnw test` and `./mvnw test
-Dcheck=all` are the checks to run. Dependencies were seeded into the local Maven repository
with `curl` (Maven's own HTTP is blocked by the same sandbox) and builds run offline
(`./mvnw -o test`).

## Solution

`git checkout solutions/ledger-http` then `./mvnw test`. The branch includes the finished
ledger it depends on.

Reset to the skeleton: `git checkout main -- java/ledger-http`.
