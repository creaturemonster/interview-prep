# Rider Dispatch — Live Coding Practice

The core of a food-delivery logistics platform in miniature: find the nearest riders to a
restaurant, respect their shifts, assign each order to exactly one rider, and stay correct when
many threads dispatch at once. It tests a classic algorithm (top-K with a bounded heap, merge
intervals), a small stateful domain, and correctness under concurrency. Every story is
**(predicted)**, not reported: it is modelled on Delivery Hero's logistics and dispatch
engineering, where Glovo's "Jarvis" dispatcher re-optimises each city every ~10 seconds and must
never publish two conflicting assignments.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Time box: **45 minutes**, as in the interview.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same four tasks, step by step: the code,
  the tests, the output you should see and why. About 1 hour 45 minutes.


## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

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

The checks call the classes and methods already in the skeleton (`Location`, `NearestRiders.find`,
`ShiftSchedule`, `Dispatcher`). The exceptions and the few other choices they expect are listed
under "What the checks expect" in [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer. Talk through the approach and its complexity first, then
write the code, then the tests.

## Fix Pass (2026-12-14, branch fix/rider-dispatch)

All four tasks implemented from the skeleton; baseline was Tests run: 2, Skipped: 1 (starter @Disabled).

- **Task 1 — Nearest K:** `Location` validates lat/lon (NaN rejected, poles/±180 valid) and uses haversine, R=6,371 km (documented trade-off vs equirectangular; antimeridian-safe). `Rider` rejects blank id (IAE) / null location (NPE). `NearestRiders.find` uses a bounded max-heap with one (distance, id) comparator for eviction and final sort, O(n log K), never pre-sized from K so `Integer.MAX_VALUE` works. Own tests: 6. Official check 1: **15/15 pass**.
- **Task 2 — Shifts:** `Shift` is a validated half-open [start, end) record; `ShiftSchedule.merge` sorts by start and folds overlapping/touching shifts (contained shifts do not shrink the end), shifts stored pre-merged, `isOnShift` start-inclusive/end-exclusive, unknown rider false/empty. `Dispatcher.nearestAvailable` filters on-shift via `LocalTime.now(injected Clock)`. Own tests: 3 (ShiftSchedule) + Dispatcher story-2 tests. Official check 2: **17/17 pass**.
- **Task 3 — Assignment:** `Order` validates blank id. `Dispatcher` rejects duplicate rider ids (IAE) / null clock (NPE); `assign` gives the nearest free on-shift rider or an explicit `NoRiderAvailable`, duplicate assigned order id throws `IllegalStateException` and leaves no trace for failed orders; `complete` looks up by value equality (equal-but-distinct String works), returns false for unknown/completed and frees nobody then; `isBusy` rejects unknown riders. Own tests: 4. Official check 3: **11/11 pass**.
- **Task 4 — Many Threads:** single synchronized lock on Dispatcher assign/complete/reads (documented cost: dispatch serialises; step-up is per-rider CAS), so no check-then-act race and no claimed-then-lost rider leak. Own concurrency tests (ExecutorService + CountDownLatch start gate: 1,000 orders/50 riders, same order ×8 threads, assign/complete loop): 3. Official check 4: **4/4 pass**.

Final counts (local Maven 3.9.11 offline, JDK 25 building release 21; `./mvnw` equivalent): own suite `./mvnw test` = **16 tests, 0 failures**; `./mvnw test -Dcheck=all` = **47 checks, 0 failures** (15 + 17 + 11 + 4).

## Solution

`git checkout solutions/rider-dispatch` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/rider-dispatch`.
