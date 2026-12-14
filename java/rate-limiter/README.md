# Rate Limiter — Live Coding Practice

A favourite live-coding task across the industry. It tests the same two things as the
ledger, a small stateful domain and correctness under many threads, plus one new skill: making
time-dependent code testable by injecting a `Clock`.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Time box: **30 minutes**, as in a real interview.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same four tasks, step by step: the code,
  the tests, the output you should see and why. About an hour and a half.


## Tech Stack

- **Java 21**, **JUnit 5, Mockito 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test`. The first real test is `@Disabled("story 1: remove this line to begin")`.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2, 3 and 4 for the others)
./mvnw test -Dcheck=all    # every check
```

The checks call `new RateLimiter(bucketSize, refillPerSecond, clock)` and `tryAcquire(clientId)`,
the two methods already in the skeleton, and expect the exceptions listed in each task's acceptance
criteria.

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer.

## Fix Pass (2026-12-14, branch fix/rate-limiter)

Implemented the skeleton independently to all four stories (review log:
`~/workspace/drills/rate-limiter-review-log.md`). Design: one synchronized
token bucket per client in a `ConcurrentHashMap`, created atomically with
`computeIfAbsent`; lazy refill from the injected `Clock`; the bucket's
last-refill timestamp is a high-water mark that never moves backwards.

- **Task 1 — Fixed Budget:** exactly N calls succeed, then all fail. Constructor
  rejects bucket size ≤ 0, negative / NaN / infinite refill rate
  (`Double.isFinite` check, since `NaN < 0` is false) and a null clock (NPE);
  `tryAcquire` rejects null/blank client ids. Own tests: 6. Official check 1: 4/4.
- **Task 2 — Refill Over Time:** lazy refill at R/s capped at capacity; unseen
  clients start full; fractional tokens accumulate (0.4 s at 2/s is not enough,
  0.5 s is); a 1e-9 epsilon in the admit comparison fixes the
  10 × 0.1 = 0.9999999999999999 trap so frequent callers are not delayed;
  a backwards clock mints nothing, takes nothing, and rewound seconds are not
  counted twice. Own tests: 7. Official check 2: 8/8.
- **Task 3 — Per-Client Isolation:** per-client buckets keyed by client id;
  exhausting or refilling one client never affects another. Own tests: 2.
  Official check 3: 1/1.
- **Task 4 — Many Threads:** per-bucket `synchronized` + `computeIfAbsent`.
  Verified exactly 50/1000 contended, exactly 1 for 8 racing first calls,
  exactly 100,000 for 8 × 25,000 tight-loop calls, exactly 10,000 for
  8 × 10,000 new clients. Mutation proof: removing `synchronized` made the
  tight-loop test fail. Own tests: 4. Official check 4: 4/4.

Final counts: own suite `./mvnw test` — **20 tests, 0 failures**.
Official checks: `-Dcheck=1` 4/4, `-Dcheck=2` 8/8, `-Dcheck=3` 1/1,
`-Dcheck=4` 4/4, `-Dcheck=all` **17/17**, all BUILD SUCCESS
(JDK 25, Maven offline against the local repository).

## Solution

`git checkout solutions/rate-limiter` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/rate-limiter`.
