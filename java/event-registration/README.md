# Event Registration — Live Coding Practice

Build the core of an event booking system: validate participants against event requirements,
enforce capacity, manage a first-in-first-out waitlist, and promote the next participant when a
place becomes available. It tests state transitions, validation, ordering, and careful handling of
duplicates. Time box: **35 minutes**.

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

The checks call only the four methods already in the skeleton. Each task's checks pass with just
that task done: the Task 3 checks watch waitlist positions, and the Task 4 checks confirm who was
promoted. [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) lists the few rules the checks pin down and the
open ones they leave alone.

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer. Talk through the data structures and return values first,
then write the code and tests.

## Fix Pass (2026-12-14, branch `fix/event-registration`)

All four tasks implemented in `EventRegistration` (no solutions branch used), with the
project's own tests expanded from 1 runnable test to 14. Official checks: **107/107 pass**
(`-Dcheck=all`); per task: Task 1 — 67/67, Task 2 — 7/7, Task 3 — 19/19, Task 4 — 14/14.
Own tests: `./mvnw test` — 14/14 pass (JDK 21).

- **Task 1 — Events and valid registration:** `addEvent` rejects duplicate ids (original
  kept), blank id/type, non-positive capacity, and malformed requirements (unknown token,
  unsupported/missing skill level, any empty token from a leading/trailing/doubled comma);
  requirements are parsed once at creation. Emails must have no whitespace, exactly one `@`,
  and non-empty local/domain parts. `business_email` rejects gmail.com, yahoo.com,
  hotmail.com and outlook.com, case-insensitively. `skill_level:X` needs an exact match;
  multiple requirements are ANDed. Failed registrations consume no place.
- **Task 2 — Waitlist and duplicates:** Per event, confirmed registrations and the waitlist
  are separate `LinkedHashSet`s: O(1) duplicate checks across both sets (a repeat returns
  `-1` and changes nothing, even with different details), FIFO waitlist positions returned
  one-based in arrival order, and waitlisted participants must still meet every requirement.
- **Task 3 — Cancellation and promotion:** Cancelling a confirmed participant promotes the
  waitlist head immediately, leaving the event at capacity; cancelling a waitlisted
  participant just closes the gap. Unknown event/participant, blank ids and second
  cancellations return `false`. A cancelled participant may re-register as a new arrival.
- **Task 4 — Registered-events lookup:** Confirmed registrations only (promotions included,
  waitlisted and cancelled excluded), sorted by `String` natural order, empty array (never
  `null`) for unknown/blank participants, and a fresh array on every call.

Open choices (left open by the checks): `null` requirements are invalid (only `""` means
none); requirement tokens are trimmed, an empty-after-trim token is malformed; skill levels
match exactly and case-sensitively; no dot is required in an email domain; ids are stored
as given.

## Solution

`git checkout solutions/event-registration` then `./mvnw test`. `SOLUTION.md` on that branch has
the interpretations it chose, the waitlist traces and model answers to the follow-up questions.

Reset to the skeleton: `git checkout main -- java/event-registration`.
