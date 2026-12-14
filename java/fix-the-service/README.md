# Fix the Service — Live Coding Practice

> **On `main`, `./mvnw test` FAILS, on purpose, with exactly 4 test failures in
> `DeliveryFeeServiceTest`.** That is the exercise, not a broken checkout. Your job in Task 1 is to
> make those 4 go green by fixing the code.

A different shape of live-coding round: you are not writing from a blank file, you are handed a small,
working-but-messy service and asked to understand it, fix it and then say how you would make it
production-ready. This reproduces a Glovo (Delivery Hero brand) round reported in 2025: "a small
service in CoderPad, one file with 4 failing tests. Understand it, fix the tests, then say how to make
it production-ready (SOLID, naming, logging, magic numbers, splitting functions)". The same process
had a bar-raiser recursion question, converting every key of a nested map from snake_case to
camelCase, which is Task 3 here. It tests reading code before changing it, finding root causes rather
than patching tests, money handling, testable time, and how you talk about code quality.
Time box: **35 minutes**.

## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test`. Expected result on `main`: **`Tests run: 17, Failures: 4, Errors: 0, Skipped: 1`**.
  The 4 failures are in `DeliveryFeeServiceTest` (Task 1). The skipped one is Task 3's first test,
  `@Disabled("task 3: remove this line to begin")`.
- The service is `src/main/java/com/amigoscode/fixit/DeliveryFeeService.java`. Its Javadoc is the
  pricing spec the tests encode.

## Fix Pass (Dec 14, 2026, branch `fix/fix-the-service`)

Baseline on `main`: `Tests run: 17, Failures: 4, Errors: 0, Skipped: 1` (as documented above).
Final: **`Tests run: 42, Failures: 0, Errors: 0, Skipped: 0`** via `./mvnw test`.

- **Task 1 — the 4 bugs, fixed in the code, no test edited:** free-delivery threshold
  `b > 30` → `b >= 30`; `Math.floor(f * 100) / 100` truncation → half-up rounding to the cent;
  EURO1 subtracted `disc` twice (inside the voucher block and again in the apply-discount
  block) → subtracted once; lunch peak `h <= 14` → `h < 14` (half-open, like the dinner window).
  After this step: 17 run, 0 failures, 1 skipped.
- **Task 2 — production-ready refactor:** money is a `Money` record in `long` cents with the
  single HALF_UP rounding rule; magic numbers are the injected `PricingRules` record
  (`PricingRules.STANDARD`); time comes from an injected `java.time.Clock` and peak windows are
  half-open `TimeWindow` records evaluated in the clock's zone (no `LocalTime.now()`, no
  test-only overload); vouchers are a sealed `Voucher` interface (`FreeDelivery`, `PercentOff`,
  `AmountOff`) behind a `VoucherCatalog` interface, looked up as an `Optional` — a null/blank
  code is handled explicitly and an unknown code is logged at INFO and ignored, with no
  swallowed exception; `System.out.println` is replaced by `System.Logger` (lazy DEBUG);
  the long method is split into `requireDeliverable`, `qualifiesForFreeDelivery`,
  `extraDistanceFee`, `smallOrderFee`, `peakSurcharge` and `applyVoucher`, inputs are a
  `DeliveryRequest` record, and validation fails fast (NaN/infinite distance and negative
  basket rejected with specific messages). The original 15 test scenarios keep the same inputs
  and expected amounts, adapted mechanically to the new API, plus 10 new service tests
  (boundaries, time zones, injected rules, amount-off floor) and a 5-test `MoneyTest`:
  DeliveryFeeServiceTest 25, MoneyTest 5.
- **Task 3 — `KeyCaseConverter.toCamelCase`:** recursive conversion at every nesting level,
  including maps inside lists (and lists inside lists); input and nested collections are never
  mutated; leading/trailing/double underscores are ignored (`_order__id_` → `orderId`);
  already-camelCase keys are unchanged; two keys converting to the same name throw
  `IllegalArgumentException` naming both originals. Stated decisions: an underscore-only key
  converts to `""`, null values are preserved, a null key throws `IllegalArgumentException`.
  KeyCaseConverterTest: 12 tests (the previously `@Disabled` test enabled, plus 10 new).

## How the Interview Runs

One task at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything below the
current task, start a timer. Read the code and the failing test output out loud before you touch
anything.

## Solution

`git checkout solutions/fix-the-service` then `./mvnw test` (all green).

Reset to the skeleton: `git checkout main -- java/fix-the-service`.

<details>
<summary>Spoiler: the 4 bugs and what the refactor changed</summary>

**The 4 bugs (Task 1)**

1. **Free-delivery threshold off by one.** `if (b > 30)` should be `>= 30`: a basket of exactly
   30.00 paid a fee. Test: `basketOfExactlyThirtyGetsFreeDelivery`.
2. **Truncation instead of rounding, on doubles.** `Math.floor(f * 100) / 100` cuts 2.9665 to 2.96
   instead of rounding half up to 2.97 (and `double` arithmetic can put `x * 100` just under a whole
   number, so floor can drop a cent even with no discount). Test:
   `percentageVoucherRoundsHalfUpToTheCent`.
3. **Voucher applied twice.** `EURO1` subtracts `disc` inside the voucher block and then again in the
   "apply discount" block, so 3.49 became 1.49. Test: `euroOffVoucherTakesOneEuroOff`.
4. **Peak window end is inclusive.** `h >= 12 && h <= 14` makes all of 14:00 to 14:59 peak; the
   dinner window next to it correctly uses `h < 21`. Test: `lunchPeakIsOverAtTwo`.

**The refactor (Task 2)**

- Money is a `Money` record holding `long` cents: exact sums, `percentOff` rounds `HALF_UP` in one
  place, `minusFloorAtZero` so a discount can never become a refund.
- Every magic number is a named field of a `PricingRules` record (`PricingRules.STANDARD`), injected
  into the service, so a new city or a pricing experiment is data, not an edit (open/closed).
- Time comes from an injected `java.time.Clock`; peak hours are evaluated in the clock's zone. No more
  `LocalTime.now()` and no test-only overload.
- Peak hours are `TimeWindow` records with one half-open `contains` ([start, end)) instead of hand-written
  hour comparisons.
- Vouchers are a `sealed interface Voucher` (`FreeDelivery`, `PercentOff`, `AmountOff`) looked up through
  a `VoucherCatalog` interface: a new kind of voucher is a new record, the catalog can become a database
  or promotions service without touching the fee logic (single responsibility, dependency inversion).
- The 100-line method is split into `requireDeliverable`, `qualifiesForFreeDelivery`,
  `extraDistanceFee`, `smallOrderFee`, `peakSurcharge` and `applyVoucher`, each a few lines, each
  named after the rule it implements. `d`, `b`, `v`, `f`, `p` are gone; inputs are a `DeliveryRequest`
  record.
- No swallowed exception: a missing voucher is an `Optional`, not a caught `NullPointerException`; an
  unknown code is logged at INFO and ignored on purpose. Invalid input (distance out of range or NaN,
  negative basket) fails fast with a message that says what was wrong.
- `System.out.println` is replaced by `System.Logger` (SLF4J in a Spring service) at DEBUG, with no
  string building when DEBUG is off.
- Tests: the original 15 scenarios kept with the same inputs and the same expected amounts, adapted
  mechanically to the new API, plus new tests on both sides of every fixed boundary, time zones,
  injected rules, and a `MoneyTest`.

</details>
