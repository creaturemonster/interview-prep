# Array Drills — Live Coding Practice

Five short array and collections problems of the kind Delivery Hero puts in its one-hour CoderPad
round: largest, second largest and kth largest; maximum subarray (Kadane); index pairs that sum to
K; a binary search over sorted order timestamps; and the rider's final destination with a
`HashSet`, rewritten with streams and `Collectors`. None is hard on its own. What the round tests
is whether you pin down the spec before typing (duplicates? empty input? what if there is no
answer?), state the complexity out loud, and then prove it with tests. Time box: **50 minutes**
for all five. The real round gives you one problem, so for a one-hour mock the interviewer picks
two or three tasks and leaves time for the questions at the end.


## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test`. The first real test is `@Disabled("story 1: remove this line to begin")`.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per drill. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=largest-elements   # the checks for Task 1
./mvnw test -Dcheck=all                # every check
```

The folders are `largest-elements` (Task 1), `max-subarray` (Task 2), `pair-sum` (Task 3),
`order-timeline` (Task 4), `destination-city` (Task 5 and its streams rewrite) and `zone-stats`
(Task 5, Follow-up 2). The checks call only the classes and methods already in the skeleton. The
stretch goals are checked too, in their own group, so they fail until you build them. The few
details the tasks leave open are listed under "What the checks expect" in
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

A check that runs longer than 10 seconds fails, so an endless loop or a deadlock shows up as a
failure instead of a build that never ends.

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer. Talk through the approach and its complexity first, then
write the code, then the tests.

## Fix Pass (2026-12-14)

All drills implemented independently (no solutions branch consulted); official checks in `checks/` used only to verify.

- Task 1 — LargestElements: single-pass largest/second-largest (distinct, `OptionalInt`, no sentinel), min-heap kth largest (duplicates counted, caller's array untouched). Own tests: 5. Official check `largest-elements`: 15/15.
- Task 2 — MaxSubarray: Kadane with `long` sums (no overflow, all-negative correct); stretch `maxSubarray` returns indices with ties to the earliest end, then shortest. Own tests: 4. Official check `max-subarray`: 12/12.
- Task 3 — PairSum: every pair via one right-to-left HashMap pass + reverse (sorted by i then j, unmodifiable result, long complement so no overflow); stretch `countPairs` in O(n) as `long`. Own tests: 4. Official check `pair-sum`: 13/13.
- Task 4 — OrderTimeline: defensive copy, sorted validation, one half-open `lowerBound` for both queries, `[from, to)` windows, long-extreme safe. Own tests: 2. Official check `order-timeline`: 18/18.
- Task 5 — DestinationCity: O(n) HashSet-of-origins version and streams/collectors rewrite with identical contract; loop errors contain "loop", multiple dead ends are all named; `Leg` rejects null cities. Own tests: 3. Official check `destination-city`: 27/27.
- Task 5 Follow-up 2 — ZoneStats: `ordersPerZone` in zone-name order (`TreeMap` grouping), `busiestZone` with alphabetical tie-break independent of hash order; `Order` rejects a null zone. Own tests: 2. Official check `zone-stats`: 11/11.

Final counts: own tests `./mvnw test` — 20 run, 0 failures, 0 skipped. Official checks `./mvnw test -Dcheck=all` — 96 run, 0 failures. Baseline before the fix pass was 2 run / 1 skipped (the `@Disabled` story-1 test, now enabled and expanded).

## Solution

`git checkout solutions/array-drills` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/array-drills`.
