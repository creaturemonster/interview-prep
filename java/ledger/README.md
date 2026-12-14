# Ledger — Live Coding Practice

The task fintech Java live-coding interviews are built around: build an in-memory bank, make
transfers safe for many threads, then answer database questions about the same problem. This is the one to repeat until it is boring.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Time box: **35 minutes** for the first three tasks, as
  in the real interview.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same four tasks, step by step: the code,
  the tests, the output you should see and why, including the deadlock, seen and fixed. About two
  hours.

Unlike the Spring Boot projects in this repo, nothing is pre-built and there is no
framework: the typical brief is *"set up an empty project in your favourite IDE and a library for
testing (JUnit, Mockito). No Spring."* That is exactly what this folder is.


## Tech Stack

- **Java 21** (language level; any newer JDK works)
- **JUnit 5, Mockito 5, AssertJ 3**
- Maven with the wrapper included
- No Spring, no database, no external services

## Getting Started

### Prerequisites

- JDK 21+

### Run Tests

```bash
./mvnw test
```

The starter test is green; the first real test is marked `@Disabled("story 1: remove this line to
begin")`. Removing that line is how you start.

In IntelliJ: File, Open, pick `pom.xml`, then Ctrl+Shift+F10 on any test class. Turn off Copilot
and any AI assistant: the interview forbids them and you want to rehearse the way you will play.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2, 3 and 4 for the others)
./mvnw test -Dcheck=all    # every check
```

The checks call the five methods already in the skeleton's `Ledger`, and expect the exception
types listed under "What the checks expect" in [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The
Task 4 checks cover the idempotency key extension only.

## How the Interview Runs

The interviewer pastes **one user story at a time** into the chat. You finish it, with tests, say
"done", and only then see the next one. Practise the same way: open
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything below the current task, start a timer.

## Rules

- Money is `BigDecimal`. Never `double`.
- Every task ends with green tests that cover its edge cases.
- Clarify before coding. Ask two questions out loud, write your assumptions down.
- Talk continuously, even alone. Silence is marked down.

## Fix Pass (2026-12-14, branch `fix/ledger`)

The skeleton is now fully implemented, independently of the solution branch, and verified
against the official checks. Per story:

- **Story 1 — Accounts.** `Ledger.open/balance/deposit/withdraw` implemented over a
  `ConcurrentHashMap<String, Account>`; money is `BigDecimal` throughout and compared with
  `compareTo`. Duplicate open uses `putIfAbsent` (atomic claim, original account and balance
  survive) and throws `IllegalArgumentException` naming the id. Unknown ids throw the new
  unchecked `AccountNotFoundException` from every operation (`balance(null)` included — a null
  id is translated before the map is touched, so no `NullPointerException` ever leaks).
  Null/blank ids and null, zero or negative amounts throw `IllegalArgumentException`; a zero
  opening balance is allowed, a negative one is not. Over-withdrawal throws the new unchecked
  `InsufficientFundsException` and changes nothing; withdrawing the exact balance works.
- **Story 2 — Transfer.** `transfer(from, to, amount)` validates the amount, both ids, the
  same-account rule and both account lookups **before** any debit, so every rejection —
  `IllegalArgumentException`, `AccountNotFoundException`, `InsufficientFundsException` —
  leaves both balances untouched. Transferring the whole balance is allowed.
- **Story 3 — Many threads.** Each `Account` owns a `ReentrantLock`; there is deliberately no
  ledger-wide lock and no `synchronized` transfer method, so unrelated transfers proceed in
  parallel. A transfer locks both accounts in ascending id order (global lock order), which
  makes the A→B / B→A deadlock cycle impossible, and the funds check sits inside the locked
  section next to the debit, closing the check-then-act race. `Account.readBalance()` takes
  the account lock itself, which is safe from callers already holding it because
  `ReentrantLock` is reentrant. Tests: 16 threads in both directions (money conserved, no
  negative balance, timeout-guarded), 100 rounds of 16 parallel withdrawals against 8.00
  (exactly 8 succeed), parallel transfers out of one account (exactly the funds present move),
  and a proof that unrelated accounts are not serialised — while a transfer waits on account
  A's held lock, a C→D transfer still completes.
- **Story 4 — Idempotency key (chosen extension).** `transfer(key, from, to, amount)` returns
  a `TransferReceipt` record (`idempotencyKey`, `succeeded()`, `detail`).
  `ConcurrentHashMap.computeIfAbsent` makes "seen this key? if not, transfer and store" one
  atomic step per key, so racing replays move money exactly once and every replay returns a
  receipt equal to the first. Insufficient funds is stored as a failed receipt (no throw) and
  stays the answer even after the account is topped up. Bad requests (unknown account, bad
  amount, same account) throw exactly as the unkeyed transfer does and are **not** stored, so
  the key can be reused once the request is fixed. Null/blank keys are rejected.

**Database follow-on (the closing questions).** In Postgres the same transfer is two row
updates in one transaction: lock both rows with `SELECT … FOR UPDATE` **in id order** at
`READ COMMITTED` (pessimistic locking — the direct analogue of the per-account locks here),
or use a single conditional `UPDATE … WHERE id = ? AND balance >= ?` and check the row count.
Optimistic locking (a `version` column, retry on 0 rows updated) suits low-contention rows and
performs badly on a hot account. A *lost update* is two transactions reading the same balance
and both writing back, the second erasing the first — exactly the race Story 3's unlocked
version exhibits; a *dirty read* is reading another transaction's uncommitted write; a
*phantom read* is a repeated query returning newly inserted rows. In DDD terms `Account` is
the aggregate (it owns the balance and the never-negative rule, guarded by its lock) and
`Ledger` is the domain service coordinating a transfer across two aggregates; CQRS would
separate the command side (open/deposit/withdraw/transfer) from the query side
(balance/reporting), potentially with its own read store.

**Verification.** Own suite: 29 tests, 0 failures (`./mvnw test`, run three times, stable).
Official checks: `./mvnw test -Dcheck=all` — Task 1: 11, Task 2: 7, Task 3: 4, Task 4: 6;
28 checks, 0 failures. Environment note: in this VM Maven's Java HTTP cannot traverse the
egress proxy, so dependencies were seeded into the local Maven repository with `curl` and
the builds run offline against that cache.

## Solution

`git checkout solutions/ledger` then `./mvnw test`. Read it after your own attempt. The
interesting parts are `Ledger.transfer` and `LedgerConcurrencyTest`, which was checked both ways:
with caller-order locking it deadlocks and times out, with id-ordered locks it passes in
milliseconds. Do that experiment yourself once so you can describe it.

Reset to the skeleton: `git checkout main -- java/ledger`.
