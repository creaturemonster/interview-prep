# Data Structure Drills — Live Coding Practice

Four short data-structure problems reported by candidates at Delivery Hero brands (talabat,
foodpanda, Glovo), which run the same style of round: one easy/medium problem, talk first, then
code and test it live. They test whether you can pick the right structure, justify its complexity
out loud, and prove it works with tests, not just type a memorised answer. The interviewer picks
**2 of the 4 tasks**. Time box: **45 minutes**.


## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test`. Each task has one test marked `@Disabled("story N: remove this line to begin")`;
  remove the line for the task you were given.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per drill. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=multiplier   # the checks for Task 1
./mvnw test -Dcheck=all          # every check
```

The folders are `multiplier` (Task 1), `ordered-set` (Task 2), `lru-cache` (Task 3) and
`dinner-plates` (Task 4). Run only the ones for the tasks you were given. The checks call only the
classes and methods already in the skeleton, including `DinnerPlates.stackCount()`. The few details
the tasks leave open are listed under "What the checks expect" in
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

A check that runs longer than 10 seconds fails, so an endless loop or a deadlock shows up as a
failure instead of a build that never ends.

## How the Interview Runs

The interviewer picks two tasks. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover
everything except the current task, start a timer. Say the approach and its complexity before
you write code, then drive it with tests.

## Fix Pass (2026-12-14, branch fix/data-structure-drills)

All four drills implemented independently (no solutions branch read), with own tests expanded and all `@Disabled` markers removed. Build used local Maven offline (`mvn test -o`) with JDK 25 building Java 21 targets because `./mvnw` wrapper download stalls in this VM; commands are otherwise equivalent to the documented `./mvnw test`.

Baseline (skeleton): 5 tests run, 1 passed, 4 skipped, BUILD SUCCESS — all main methods threw `UnsupportedOperationException`.

Final:
- Task 1 Multiplier: shift-and-add on `long` magnitudes, overflow `ArithmeticException("integer overflow")`. Own tests 5/5; official checks 26/26.
- Task 2 OrderedSet: `LinkedHashSet` backing, duplicate push no-op, unmodifiable detached snapshots, intersect in this-set order. Own tests 7/7; official checks 16/16.
- Task 3 LruCache: `HashMap` + own doubly linked list with sentinels, all public operations synchronized for the thread-safety stretch. Own tests 4/4; official checks 10/10 (including `Stretch_ThreadSafety`).
- Task 4 DinnerPlates: list of stacks + `TreeSet` of non-full indices, right-end trimming. Own tests 5/5; official checks 12/12.

Totals: own tests `./mvnw test` 21/21 passed; official checks `./mvnw test -Dcheck=all` 64/64 passed. Each individual `-Dcheck=<folder>` run also passed.

## Solution

`git checkout solutions/data-structure-drills` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/data-structure-drills`.
