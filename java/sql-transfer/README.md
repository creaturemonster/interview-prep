# SQL Transfer — Live Coding Practice

The second half of a fintech technical interview is database questions about the transfer you
just wrote in Java: *"which isolation level fixes it"*, *"pessimistic or optimistic"*, *"what does
`SELECT ... FOR UPDATE` do"*. This project makes you **see** each answer instead of memorising it.

No Docker, no Postgres install: it runs on an in-memory **H2** database in PostgreSQL
compatibility mode. Everything transfers to Postgres one to one (the SQL is the same); only the
error messages differ. `Database.java` and the `TwoSessions` test helper are given: they are the
environment. You write the transfer variants and the tests that prove what each one does.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Budget one evening.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same five tasks, step by step: the code,
  the tests, the output you should see and why. About two hours.

Either way, take a page of notes. Those notes become your Q&A answers.


## Tech Stack

- **Java 21**, plain **JDBC**
- **H2 2.3** in-memory, `MODE=PostgreSQL`
- **JUnit 5, Mockito 5, AssertJ 3**, Maven wrapper
- No Spring, no JPA, no ORM

## Getting Started

- JDK 21+
- `./mvnw test`. `databaseIsWiredUp` is green; the first real test is
  `@Disabled("story 1: remove this line to begin")`.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2 to 5 for the others)
./mvnw test -Dcheck=all    # every check
```

The checks call the three transfer methods already in `Transfers`, plus a few `public static` SQL
helpers and the Task 5 method. Their names are listed under "What the checks expect" in
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). `-Dcheck=5` only compiles once you have written
`transferOneStatement`, and `-Dcheck=all` needs every task done.

## What Is Given

- `Database`: a fresh, isolated in-memory schema per instance;
  `accounts(id, balance decimal(18,2) check (balance >= 0), version int)`. Every `connect()` is a
  new session with autocommit **off**.
- `TwoSessions` (test scope): runs two sessions on two threads and lets a test script the
  interleaving step by step, which is the only way to make a race deterministic.

## Two Things the Solution Learned From Real Threads

Both found by running the transfers from four threads, not by reasoning, and both worth saying
out loud in the interview:

1. **A plain `UPDATE` takes a row lock too.** The optimistic and one-statement variants had no
   `FOR UPDATE` anywhere and still deadlocked when two transfers ran in opposite directions,
   because each `UPDATE` holds its row until commit. Every variant therefore writes the two rows in
   id order, the same rule as the Java ledger.
2. **Optimistic locking thrashes on a hot row.** Four threads on the same two accounts produced
   twenty consecutive version conflicts and the retry loop gave up. Jittered backoff fixes the
   test; the lesson is that optimistic locking is for rarely contended rows, and a hot account
   belongs under `FOR UPDATE`. That is why ledgers lean pessimistic.

## Solution

`git checkout solutions/sql-transfer` then `./mvnw test`. The tests are the
documentation: each one is named after the anomaly it shows or prevents.

Reset to the skeleton: `git checkout main -- java/sql-transfer`.

## Fix Pass (2026-12-14)

Implemented independently on branch `fix/sql-transfer`; the guided document and the
solutions branch were not copied. Verified with the official checks only.

### What was built

- **Task 1 — Naive transfer.** `transferNaive` runs read, check, debit, credit and
  commit in one transaction and rolls back on any failure. The helpers
  `readBalance`, `writeBalance` and `naiveSteps` run on a caller-supplied
  connection and never commit. `naiveSteps` reads both balances before writing
  either, so an unknown receiver fails before any debit is staged. Shared
  validation applies to every variant: same account, null amount and
  non-positive amount throw `IllegalArgumentException` (the same-account message
  contains "same account"); an unknown account throws
  `IllegalArgumentException` containing "no such account: <id>"; insufficient
  funds throws `InsufficientFundsException`; transferring the whole balance is
  allowed.
- **Task 2 — Lost update reproduced.** Scripted two-session tests assert the
  wrong balances on purpose: both sessions read 100, both commit, and A ends with
  only the second debit while B keeps only the second credit, because each
  session's write was computed from its own stale read. The same script at
  REPEATABLE READ fails the second writer with SQLSTATE 40001 and A keeps the
  first session's write.
- **Task 3 — Pessimistic locking.** `transferPessimistic` locks both rows with
  `SELECT ... FOR UPDATE` (helper `lockAndRead`) in id order before reading
  balances. A second session's lock request is still blocked 300 ms later, then
  reads the committed value. Locking in opposite orders deadlocks, and the
  database fails at least one side.
- **Task 4 — Optimistic locking.** `transferOptimistic` reads balance and
  version (`readVersioned`, record `Versioned`), then writes with
  `writeIfVersion`, a conditional update that also increments the version and
  reports whether a row changed. A zero-row update means a conflict: the attempt
  rolls back and retries in a fresh transaction with small jittered backoff,
  bounded by the attempt budget (default 100; a second constructor,
  `Transfers(Database, int)`, sets it). On exhaustion it throws
  `IllegalStateException` containing "gave up after <attempts>" and changes
  nothing. Writes are issued in id order because a plain UPDATE also takes a
  row lock. A successful transfer increments the version of both rows by one.
- **Task 5 — One-statement transfer.** `transferOneStatement` debits with a
  single guarded UPDATE (`balance = balance - ? ... AND balance >= ?`) and
  credits with a single UPDATE, in id order. A zero row count on the debit is
  ambiguous, so the code checks whether the account exists: a missing account
  is reported as "no such account: <id>" and an existing one as insufficient
  funds.

### Verification

- Baseline before changes: Tests run: 2, Skipped: 1, BUILD SUCCESS.
- Own tests after the fix: Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
  (TransfersTest 19 including the 8 shared-rule tests exercised against all
  four variants, AnomaliesTest 9, ConcurrentTransfersTest 3; four real threads
  transferring in both directions conserve money for the pessimistic, optimistic
  and one-statement variants).
- Official checks: `-Dcheck=1` 11 tests, `-Dcheck=2` 2 tests, `-Dcheck=3` 13
  tests, `-Dcheck=4` 14 tests, `-Dcheck=5` 13 tests, all BUILD SUCCESS.

### Post-task questions

**Name the four isolation levels and the anomaly each one still allows.**
READ UNCOMMITTED still allows dirty reads, where a transaction sees another
transaction's uncommitted changes that may later roll back. READ COMMITTED
prevents dirty reads but still allows non-repeatable reads and lost updates,
because each statement sees the latest committed data and nothing ties a later
write to an earlier read. REPEATABLE READ prevents non-repeatable reads by
holding a snapshot, but in general still allows phantom reads, where a repeated
range query returns newly inserted rows (Postgres's snapshot implementation
also prevents phantoms, but it can still abort writers with a serialization
failure). SERIALIZABLE allows none of these anomalies, but it still allows
serialization failures, so the application must be ready to retry aborted
transactions.

**Postgres default is READ COMMITTED. What changes at REPEATABLE READ? At
SERIALIZABLE? Which one would you use for the transfer, and what does your
application do on error 40001?**
At REPEATABLE READ every statement in the transaction reads from one snapshot
taken at the first statement, so reads are repeatable, and a transaction that
tries to update a row changed since its snapshot is aborted with SQLSTATE
40001 instead of silently overwriting it. At SERIALIZABLE Postgres adds
predicate locking (Serializable Snapshot Isolation) and aborts any transaction
whose execution cannot be equivalent to some serial order, also with 40001.
For this transfer I would keep READ COMMITTED and take explicit
`SELECT ... FOR UPDATE` row locks, because the transfer touches known rows and
the lock makes the read-modify-write atomic without paying for whole-transaction
retries. On a 40001 the application must roll back and retry the whole
transaction from the beginning, with a bounded number of attempts and backoff,
because the error means "your snapshot lost", not "your data was wrong".

**FOR UPDATE vs FOR SHARE? What is SKIP LOCKED for?**
`SELECT ... FOR UPDATE` takes an exclusive row lock: other transactions that
try to lock or update the row wait, and it is the right choice when the reader
intends to modify the row, as a transfer does. `SELECT ... FOR SHARE` takes a
shared lock that blocks writers but lets other FOR SHARE readers proceed, and
it suits read-then-validate work where several readers may coexist but no one
may change the row underneath them. `SKIP LOCKED` makes a locking query skip
rows that are already locked instead of waiting, which is built for job-queue
patterns where many workers claim rows from a table and any unclaimed row is
as good as any other.

**How does Postgres detect a deadlock, and what does the application do when
it gets one?**
Postgres runs a deadlock detector (by default every second, controlled by
`deadlock_timeout`) that builds a waits-for graph of blocked transactions, and
when it finds a cycle it aborts one transaction in the cycle with a "deadlock
detected" error (SQLSTATE 40P01) so the others can proceed. The application
treats that error as retryable: it rolls back and retries the whole
transaction, ideally with backoff, and it reduces how often retries are needed
by always locking rows in a consistent order, such as id order.

**Pessimistic or optimistic for a bank ledger? Why?**
Pessimistic locking fits a bank ledger better. Ledger accounts include hot
rows, such as settlement or fee accounts, that many transactions touch at
once, and optimistic retries thrash on hot rows: in this project's own
four-thread test the optimistic variant hit twenty consecutive version
conflicts before jittered backoff saved it. A `FOR UPDATE` lock instead makes
contenders queue in order, holds the lock only for the short in-transaction
critical section, and never wastes completed work, at the cost of blocking
readers of those rows and of needing a consistent lock order to avoid
deadlocks. Optimistic locking is the better tool for rarely contended rows,
such as a user profile, where conflicts are exceptional and holding a lock
across user think time would be worse.

**Where would you put an index on this table, and why is balance not a
candidate?**
The primary key on `id` already provides the index every transfer uses,
because each statement finds its rows by account id, and a secondary index is
only worth adding for a real access pattern such as looking accounts up by an
owner or external reference column if one existed. `balance` is not a
candidate because no query in this workload searches or sorts by balance, its
values change on every transfer so the index would be rewritten constantly,
and a numeric column with ever-shifting values gives the planner nothing
selective to exploit; an index that no query uses is pure write cost.
