# Flight Feasibility API — Interview Practice

A Spring Boot REST API designed as a **live coding interview practice repository**. Unlike the other
projects in this repo, this one is a **build-from-scratch** exercise: the app runs, the HTTP contract
is in place, and everything behind it is empty. The candidate implements the business rules from the
assessment brief below.

The brief is reproduced **exactly as a real company issued it** — including the parts that are
ambiguous. Working out what the rules actually mean, asking about the gaps, and defending the
decisions is a large part of what is being assessed. Do not expect the brief to answer every
question.

## Tech Stack

- **Java 25**
- **Spring Boot 4.0.2**
- **Maven**
- No database, no external services — everything is in memory

## Getting Started

### Prerequisites

- Java 25+
- Maven 3.9+ (the wrapper is included)

### Run the Application

```bash
./mvnw spring-boot:run
```

The app starts on **http://localhost:8080**.

### Run Tests

```bash
./mvnw clean test
```

### Try the Endpoint

```bash
curl -X POST http://localhost:8080/api/flights/feasibility \
  -H 'Content-Type: application/json' \
  -d '{
        "flightNumber": "IB2570",
        "takeOffTime": "10:30",
        "passengers": 180,
        "departureLatitude": 41.3851,
        "departureLongitude": 2.1734,
        "arrivalLatitude": 51.5074,
        "arrivalLongitude": -0.1278
      }'
```

Right now this returns a `500` — the controller throws `UnsupportedOperationException`. Making it
return a real answer is Task 3.

---

## The Assessment

> ### Flight Feasibility Assessment
>
> Build a REST API that determines whether a flight plan is feasible based on a set of business
> rules.
>
> The API receives a flight plan containing:
>
> - Flight number
> - Take-off time
> - Number of passengers
> - Departure latitude and longitude
> - Arrival latitude and longitude
>
> The application must calculate the flight distance using the **Haversine formula** and evaluate the
> flight against the following rules:
>
> **Maximum flight range**
> - Flights with 150 passengers or fewer cannot exceed 12,000 km.
> - Flights with more than 150 passengers cannot exceed 8,000 km.
>
> **Long-distance flights**
> - Flights longer than 9,000 km must take off between 06:00 and 14:00.
>
> **Westbound flights**
>
> Flights travelling west must:
> - take off before 15:00, and
> - not exceed 3,000 km.
>
> The API should return:
> - whether the flight is feasible;
> - a list of feedback messages explaining which rules were violated.
>
> **Additional expectations:**
> - Follow clean code principles.
> - Write unit tests.
> - Keep the solution maintainable and easy to extend.

---

## What You Get

```
src/main/java/com/amigoscode/interview/
├── FlightFeasibilityApplication.java
└── flight/
    ├── FlightPlanController.java    ← POST /api/flights/feasibility, body throws (Task 3)
    ├── FlightPlanRequest.java       ← the request contract, matching the brief's input fields
    └── FeasibilityResponse.java     ← the response contract: feasible + feedback
```

The three `flight/` classes exist so your JSON matches a known shape and the interviewer can call
your endpoint. **Everything else is yours to design and create** — the distance calculation, the
rules, the domain model, validation, error handling and all the tests.

You are free to restructure, rename and repackage anything, including those three classes, as long as
the endpoint keeps working.

## What You Build

- `POST /api/flights/feasibility` returns `{ "feasible": true|false, "feedback": [...] }`
- The Haversine distance calculation (implement it — do not add a geo library)
- The three rule groups from the brief
- Unit tests, including the boundaries
- Whatever structure makes a fourth rule cheap to add

Pick tasks from [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) according to level.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2, 3, 4, 5, 6, 8, 9 and 12 for the others)
./mvnw test -Dcheck=all    # every check
```

Most checks call the endpoint over HTTP, the way the interviewer would, so the checks for Tasks 2,
5, 6, 8, 9 and 12 need Task 3 done first. The checks leave the brief's open questions open: no
flight in them sits on a boundary, so you can read "between 06:00 and 14:00" your own way and still
pass. Tasks 7, 10, 11 and 13 have no checks, because their answer is your own design.
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) lists exactly what the checks expect.

## Solution

`git checkout solutions/flight-feasibility` then `./mvnw test`. Read it after your own attempt.
`SOLUTION.md` on that branch lists every gap in the brief, the reading the solution chose and the
alternatives, plus model answers to the discussion questions.

Reset to the skeleton: `git checkout main -- java/flight-feasibility`.

## Notes for Interviewers

The brief is vague in several places on purpose. The strongest signal in this exercise is **whether
the candidate notices, asks, and then states a decision** rather than guessing silently. Worth
probing whichever tasks you pick:

- Is a distance exactly equal to a limit allowed, or not? Same question for each time boundary.
- Which passenger band does exactly 150 fall into?
- What does "travelling west" actually mean, given only two longitudes?
- `takeOffTime` is a time with no date and no timezone — 06:00 where?
- Should one violation stop the evaluation, or should all of them be reported?

None of these have a single correct answer in the brief. A candidate who says "I read it this way,
here's why, and here's the test that pins it" is doing the job. A candidate who cannot say which way
they went has not read their own code.

The fastest way to find out whether the design is genuinely extensible is Task 10 — hand them a new
rule and watch which files they open.

---

## Fix Pass (Dec 14, 2026)

Implemented from scratch against the brief, Tasks 1–13, without reading the solutions branch.
All 13 tasks are addressed; Tasks 7, 10, 11 and 13 are design tasks with no official checks.

### Design decisions for the brief's ambiguities

| Question | Decision |
|---|---|
| Distance exactly at a limit (12,000 / 8,000 / 3,000 km) | **Allowed** — "cannot exceed" means only `distance > limit` violates |
| Exactly 150 passengers | **12,000 km band** ("150 passengers or fewer") |
| Exactly 9,000 km | **Not long-distance** — "longer than 9,000 km" is strict |
| "Between 06:00 and 14:00" | **Inclusive** — 06:00 and 14:00 are allowed |
| Westbound "before 15:00" | **Strict** — 15:00 itself is too late (deliberately different from the window above) |
| "Travelling west" | **Shortest way round**: longitude difference normalised into (−180, 180]; westbound iff negative. Tokyo→LA is eastbound, LA→Tokyo westbound, due south on one meridian is not westbound |
| Timezone of `takeOffTime` | None exists in the brief; treated as a plain local time at departure, compared as `LocalTime` |
| One violation or all | **All** — every rule runs; one message per broken condition (four at most from the brief's rules) |
| Infeasible vs bad request | Infeasible = `200` with `feasible:false`; invalid fields = `400` naming every bad field at once; malformed JSON / bad time / wrong type = `400` JSON `ProblemDetail`, no trace; `text/plain` = `415`. No catch-all exception handler |
| Haversine near antipodes | The `a` term is clamped to [0, 1] so `asin` never returns NaN |

### Structure

- `Coordinates`, `HaversineDistanceCalculator` (R = 6,371 km, hand-written), `Direction`
  (shortest-way-round west test), `FlightPlan` (validated domain record), `Violation`
  (stable code + message).
- `FlightRule` interface; one `@Component` per rule in `flight/rule/`, discovered by Spring into
  the service's `List<FlightRule>` in `@Order` sequence — the service names no concrete rule and
  computes the distance once (Task 7). Feedback order is therefore deterministic.
- Rules: `MaximumRangeRule` (1), `LongDistanceWindowRule` (2), `WestboundRule` (3, two
  conditions = up to two messages), `NightDepartureRule` (4 — the Task 10 addition: no take-offs
  in [23:00, 05:00), written with `||` because the window spans midnight; added as one new class
  with no edits to existing rules or the service).
- `FlightLimits`: every threshold bound type-safely from `flight.limits` in `application.yml`
  via `@ConfigurationProperties`, brief values as defaults, `@Validated` so bad config fails at
  startup (Task 11). Rules also construct with `FlightLimits.defaults()` for Spring-free tests.
- Task 13: rules emit `Violation(code, message)` with stable codes (`MAX_RANGE_EXCEEDED`, …);
  the HTTP contract stays `feedback: List<String>` (messages only) so existing clients and the
  checks are unaffected — surfacing codes later is an additive change, and codes are the seam a
  `MessageSource` translation would hang off.
- Task 4: SLF4J `LoggerFactory` logging in the controller; no `System.out` anywhere in `src/main`.
- Task 8: `spring-boot-starter-validation` added; constraints on `FlightPlanRequest`, `@Valid` on
  the controller parameter, `ApiExceptionHandler` reports all field errors at once by JSON name.

### Final counts

- Own tests: `./mvnw test` — **60 tests, 60 passed** (unit tests per rule including every
  boundary above, service test pinning the four-message case and message order, MockMvc endpoint
  tests for feasibility, validation and bad-input handling, plus the context test).
- Official checks: `./mvnw test -Dcheck=all` — **62 checks, 62 passed** (Tasks 1, 2, 3, 4, 5, 6,
  8, 9, 12). Sandbox note: direct Java TCP to `localhost` is blocked in this environment, so the
  HTTP checks were run with `-DargLine="-Djava.net.preferIPv6Addresses=true"` (IPv6 loopback),
  the same workaround as the bookstore project; without it the check client is intercepted before
  it reaches the app. The endpoint behaviour itself is also covered in-memory by MockMvc tests.
- Baseline before the fix pass: 1 context test passing, endpoint throwing
  `UnsupportedOperationException` (README example returned 500).
