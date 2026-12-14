# URL Shortener — Live Coding Practice

The other common first-round task. Same shape as the load balancer: a small
domain, a strategy to plug in, and a concurrency story at the end where the whole answer is
`computeIfAbsent`.

Two ways to work through it:

- **Challenge:** [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md). The stories and acceptance criteria
  only, the way the interview runs. Time box: **30 minutes**.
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

Tasks 1 and 2 only use `new UrlShortener()`, `shorten` and `expand`, already in the skeleton.
Tasks 3 and 4 need the classes listed under "What the checks expect" in
[`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer.

## Solution

`git checkout solutions/url-shortener` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/url-shortener`.

## Fix Pass (2026-12-14, branch `fix/url-shortener`)

Implemented the skeleton fully, independently of the solutions branch.
Baseline before changes: `./mvnw test` ran 2 tests, 1 skipped (the
`@Disabled` story-1 test); `shorten`/`expand` threw
`UnsupportedOperationException`.

- **Task 1 — Shorten and Expand:** `UrlShortener` stores codes in two
  concurrent maps. Input is trimmed, then validated as an absolute
  `http`/`https` URL (scheme case-insensitive) with a host via
  `java.net.URI`; null, blank, schemeless, wrong-scheme and hostless
  input throws `IllegalArgumentException`. `expand` returns
  `Optional.empty()` for unknown codes and for `null`, and returns the
  trimmed URL exactly as supplied otherwise.
- **Task 2 — Idempotent:** shortening consults the URL→code map first
  (atomically, see Task 4), so the same URL — with or without surrounding
  whitespace — always returns the same code.
- **Task 3 — Pluggable Code Generation:** new `CodeGenerator` interface
  (`String next()`, lambdas work), `Base62CounterGenerator` (atomic
  counter; `encode` uses alphabet `0-9a-zA-Z`, so `0`→`0`, `61`→`Z`,
  `62`→`10`, `100`→`1C`, `62^7-1`→`ZZZZZZZ`; negative start rejected)
  and `RandomCodeGenerator` (8-char default; each char
  `random.nextInt(62)`; length < 1 rejected). The shortener uses the
  generator's code as-is, claims it with `putIfAbsent` on the reverse
  map, and retries on collision — bounded at 100 attempts, then throws
  `IllegalStateException` with a message containing `no free code`.
  A taken code is never overwritten; its first owner keeps it.
- **Task 4 — Many Threads:** `shorten` is
  `codeByUrl.computeIfAbsent(url, ...)`, so 20 threads shortening the
  same URL trigger exactly one generator call and one code, and the
  reverse map is claimed inside the same mapping function so it can
  never lag. Different URLs racing for the same candidate code resolve
  through `putIfAbsent` + retry, never sharing a code.

Final counts (JDK 25 building the Java 21 target, `./mvnw -o test`):

- Own tests: **34 run, 0 failures, 0 skipped** (30 in `UrlShortenerTest`
  across stories 1–3, 4 in `UrlShortenerConcurrencyTest`).
- Official checks, run per task and combined: Task 1 = 13/13,
  Task 2 = 2/2, Task 3 = 8/8, Task 4 = 3/3;
  `./mvnw test -Dcheck=all` = **26 run, 0 failures**.
- Task 4 checks re-run twice more and the own concurrency tests
  re-run once more: all green, no flakiness observed.
