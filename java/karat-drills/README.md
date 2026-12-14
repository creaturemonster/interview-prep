# Karat Drills — Live Coding Practice

Nineteen Karat-style coding questions, one package each, rebuilt from a question bank of real Karat
screens for the Java (+ React) skillset. Karat runs the first technical interview for a long list of
companies, and the coding half always has the same shape: you get a page of plain Java that models a
small back-office system (a gym, a clinic, a license pool, a stock ledger), one provided test is red
because of a bug, and once it is green you add two functions to a written spec with their tests
provided. Sometimes there is a third part. The interviewer watches whether you run the test and read
the failure before you type, whether you handle the empty case and the unknown id without being told,
and whether you can finish Part 2 in the time left. Time box: **35 minutes per drill**, in the real
screen you get one drill. The theory half of the screen is in
[`../KARAT.md`](../KARAT.md), with every question from the bank answered.

## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test` is green on `main`: every drill's test class is `@Disabled` until you start it.
- Pick a drill from [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). Open its test class under
  `src/test/java/com/amigoscode/karat/<drill>/`, delete the class-level `@Disabled` line, run
  `./mvnw test -Dtest='**/karat/<drill>/*Test'`. The Part 1 test is red: that is the exercise.
- When Part 1 is green, delete the `@Disabled("part 2: ...")` lines, which reveals the Part 2 tests,
  exactly as Karat reveals them. The Part 2 methods exist as stubs that throw
  `UnsupportedOperationException`; the Javadoc on each stub is the spec.

## How the Interview Runs

One drill, one timer, parts in order. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover
everything below the current part, and read the code and the failing test out loud before you touch
anything. Practise without an AI assistant; you will not have one in the screen.

## Solution

`git checkout solutions/karat-drills` then `./mvnw test` (all green, every `@Disabled` removed, plus
extra edge-case tests the Karat tests miss).

Reset to the skeleton: `git checkout main -- java/karat-drills`.

<details>
<summary>Spoiler: the planted bug in every drill</summary>

| Drill | Part 1 bug |
|---|---|
| `gym` | Conversion rate divides two ints before multiplying by 100.0, so 4 of 6 is 0.0 |
| `stocks` | `max()`/`min()` call `getAsInt()` on an empty stream and the average divides by zero; the spec says -1 |
| `payments` | `getBalance` only adds CREDIT transactions and never subtracts DEBIT |
| `clinic` | The no-show loop counts every appointment that is not COMPLETED |
| `fooddelivery` | The "active" check leaves out OUT_FOR_DELIVERY |
| `games` | The wins loop counts LOSS |
| `music` | Total plays and unique songs are computed over completed plays only |
| `equipment` | Cancelled reservations still block the slot, and `cancelReservation` returns the opposite boolean |
| `access` | `isAuthorized` compares levels with `==` instead of by rank |
| `stockledger` | `applyInventoryUpdate` never compares `updatedAt`, so a stale update overwrites the record |
| `devices` | Only the status name is validated, never the transition table |
| `notifications` | `getOrderNotifications` collects the order id instead of the notification id |
| `alerts` | `hasOpenAlert` returns on the first alert of the service, open or not |
| `licenses` | `isLicenseAvailable` checks the status and ignores the assigned user |
| `compute` | Every reservation consumes capacity, not only ACTIVE ones |
| `syncqueue` | `countPendingUpdates` counts every FAILED update, retryable or not |
| `crm` | `findByEmail` compares case-sensitively |
| `bank` | TRANSFER is treated as a credit |
| `snippets` | Five separate ones: a null `Boolean`, a leaked `Date`, an in-place sort, a mutated `HashSet` key, `Optional.get()` |

</details>

## Fix Pass (2026-12-14, branch `fix/karat-drills`)

All 19 drills solved independently from the Javadoc/test specs (no solutions branch read). Every `@Disabled` annotation removed (19 class-level + 49 method-level = 68). Final verification: `mvn -o test` — **Tests run: 92, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (JDK 25, release 21). Baseline on `main` was 92 run / 92 skipped.

| Drill | Tests | Fix summary |
|---|---|---|
| access | 6 | Rank comparison in `isAuthorized`; sorted `getUserIdsAtOrAbove`; `getCountByLevel` omits empty levels |
| gym | 4 | Double conversion rate (0-member guard); workouts per member, unknown ignored, averages omit no-workout members; revenue SILVER 2999 / GOLD 4999 cents |
| payments | 3 | `getBalance` subtracts DEBIT; per-account average of absolute amounts, no-tx accounts omitted |
| games | 3 | Wins count WIN; `addMatchResult` ignores unknown players; average score by outcome, present outcomes only |
| clinic | 3 | No-show counts `NO_SHOW` only; visits stored, unknown doctor ignored; average duration by type |
| equipment | 7 | Cancelled reservations no longer block; `cancelReservation` boolean fixed; sorted active ids; minutes by status with both keys always present |
| stocks | 3 | Empty collection returns -1 / -1 / -1.0; biggest change on date-sorted copy, max absolute, first tie wins, null if <2 |
| music | 4 | Totals/unique over all plays, rate over completed; most-played (tie smallest id), average listen time, most active listener (tie smaller id, -1 empty) |
| notifications | 4 | Returns notification ids; updates deduped via `Set<Update>` per notification, counts new only |
| alerts | 4 | `hasOpenAlert` scans all alerts of the service; attempts recorded (incl. resolved), counts omit unattempted |
| licenses | 12 | Availability requires AVAILABLE + no assigned user (empty string counts as assigned); checkout lowest available id, one per user; return clears all fields |
| compute | 3 | Only ACTIVE consumes capacity; `addReservation` gated on pool + available capacity; reserved-by-customer omits zero totals |
| stockledger | 8 | Stale updates (`updatedAt` < record) ignored, equal applied; preview is non-mutating Integer diff / null; available by SKU floored at 0, zero SKUs present |
| fooddelivery | 4 | OUT_FOR_DELIVERY is active; deliveries per order, averages per restaurant; fees: ceil km, base 2+1/km, >=50 free, >=30 half (unrounded) |
| crm | 4 | Case-insensitive email search; validation sorted failing fields / null unknown; city summary lowercased+trimmed, blank under "" |
| bank | 4 | TRANSFER is a debit; `balances` running map updated on add; type summary with Integer count / Double total, present types only |
| syncqueue | 4 | Pending = PENDING + retryable FAILED only; `queueUpdate` validates without consuming ids; cancel touches PENDING only |
| devices | 7 | Transition table enforced in `updateDeviceStatus`; register only supported/new/REGISTERED; maintenance due = ACTIVE + day <= current, sorted |
| snippets | 5 | `Boolean.TRUE.equals`; defensive Date copy in/out; non-mutating lambda sort; remove-mutate-add on rename; `orElseThrow(ProductNotFoundException)` |

There is no `checks/` harness for this project; the provided JUnit suite with all `@Disabled` removed is the official check.
