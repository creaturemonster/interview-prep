# Load Balancer — Live Coding Practice

A classic **first live-coding round** task at fintech companies. Simple on purpose: the marks are
for clean structure, edge cases, tests and how you talk, not for algorithms.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only; you design the code and the tests. Time box: **30 minutes**, as in the interview.
- **Guided:** [`TASKS_GUIDED.md`](TASKS_GUIDED.md). The same five tasks, step by step: the code,
  the tests, the output you should see and why. About an hour and a half. Then do the challenge
  against the clock.

Plain Java, no framework, own IDE, JUnit and Mockito: the usual interview setup.


## Tech Stack

- **Java 21** (language level; any newer JDK works)
- **JUnit 5, Mockito 5, AssertJ 3**
- Maven with the wrapper included
- No Spring, no database

## Getting Started

### Prerequisites

- JDK 21+

### Run Tests

```bash
./mvnw test
```

The starter test is green; the first real test is marked `@Disabled("story 1: remove this line to
begin")`. Removing that line is how you start.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2 to 5 for the others)
./mvnw test -Dcheck=all    # every check
```

The checks call a few names the skeleton does not have yet, such as `size()`,
`NoInstancesException`, `SelectionStrategy` and `RoundRobinSelection`. The full list is under
[What the checks expect](INTERVIEW_TASKS.md#what-the-checks-expect).

## How the Interview Runs

One user story at a time, in the chat. Finish it with tests, say "done", get the next one. Open
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything below the current task, start a timer.

## Fix Pass (2026-12-14, branch `fix/load-balancer`)

All five tasks implemented independently (no solutions branch read), each verified with its
official checks before moving on:

- **Task 1 — Register:** `LinkedHashSet` storage; capacity `<= 0` throws
  `IllegalArgumentException`; duplicate or full returns `false`; `register(null)` throws
  `NullPointerException`; added `int size()`.
- **Task 2 — Unregister:** returns whether the address was present; removal frees capacity.
- **Task 3 — Get:** new unchecked `NoInstancesException` on empty; default constructor uses
  random selection (`ThreadLocalRandom`, uniform over a snapshot list).
- **Task 4 — Strategy:** `SelectionStrategy` interface (`String select(List<String>)`) with
  `RandomSelection` and `RoundRobinSelection`; second constructor
  `LoadBalancer(int, SelectionStrategy)` rejects a null strategy with `NullPointerException`;
  registration order comes from the `LinkedHashSet`; round robin adapts to mid-cycle
  unregisters because it indexes a fresh snapshot each call; the counter is an
  `AtomicInteger` mapped with `Math.floorMod`, so it stays valid after wrapping past
  `Integer.MAX_VALUE` (self-tested via a package-private counter-seam constructor starting
  at `Integer.MAX_VALUE - 1`).
- **Task 5 — Thread safety:** all `LoadBalancer` state access is `synchronized` (tiny
  critical sections; the register check-then-act is atomic, so a last-slot race has exactly
  one winner), `get()` selects from a snapshot copy, and `RoundRobinSelection` is exactly
  even under concurrent use even without the balancer's lock.

Verification (JDK 25, Maven offline): baseline `./mvnw test` was 2 run / 1 skipped; final
own suite **26 tests, all passing**; official checks per task 5 + 2 + 4 + 4 + 4, and
`./mvnw test -Dcheck=all` **19 checks, all passing**.

## Solution

`git checkout solutions/load-balancer` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/load-balancer`.
