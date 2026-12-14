# String Drills — Live Coding Practice

Five short string problems, all reported from Delivery Hero's live-coding and bar raiser rounds.
None needs a framework; what the interviewer watches is how you pin down an underspecified problem,
how you walk a string with indexes instead of reaching for a library call, and whether you can write
the test cases yourself. Task 4 (Valid Word Abbreviation, from a 2026 bar raiser) is the same
two-pointer skill as Task 3: parse a digit run as a count and move the pointers past it without
expanding anything. Task 5 ends with a rewrite in streams and lambdas, because the interviewer wanted
to see the candidate is comfortable with modern Java. Delivery Hero runs this on CoderPad with no
autocomplete, so practise with the IDE's suggestions switched off. Time box: **45 minutes** for all
five; in the real round expect one or two of them.

## Tech Stack

- **Java 21**, **JUnit 5, AssertJ 3**, Maven wrapper. No Spring, no database.

## Getting Started

- JDK 21+
- `./mvnw test`. The first real test is `@Disabled("story 1: remove this line to begin")`.

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per drill. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=count-words   # the checks for Task 1
./mvnw test -Dcheck=all           # every check
```

The folders are `count-words` (Task 1), `find-and-replace-pattern` (Task 2),
`ocr-damaged-compare` (Task 3), `valid-word-abbreviation` (Task 4) and `palindrome` (Task 5, both
versions). The checks call only the methods already in `StringDrills`. The few details the tasks
leave open are listed under "What the checks expect" in [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

A check that runs longer than 10 seconds fails, so an endless loop or a deadlock shows up as a
failure instead of a build that never ends.

## How the Interview Runs

One user story at a time. Open [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md), cover everything
below the current task, start a timer.

## Fix Pass (2026-12-14)

All five drills implemented independently in `StringDrills`, with own tests expanded
in `StringDrillsTest` (the `@Disabled` story-1 test enabled; 8 own tests, all passing).
Verified with JDK 25 (Java 21 target), `./mvnw test -o`:

- Task 1 `countWords`: single pass, "inside a run" flag + run-has-letter/digit; null/blank = 0,
  punctuation-only runs are not words. Official checks: **15/15**.
- Task 2 `findAndReplacePattern`: first-appearance numbering of both strings (bijective by
  construction), order and duplicates kept, new result list, nulls throw NPE. Checks: **10/10**.
- Task 3 `couldBeEqual`: two pointers, pending-unknown counters per side cancelled in bulk
  (no expansion); case-sensitive, count 0 = no unknowns. Checks: **15/15**.
- Task 4 `isValidAbbreviation`: two pointers, digit runs parsed as one count with early
  overrun exit (no overflow on 20-digit counts); a run starting with `0` is invalid.
  Checks: **16/16**.
- Task 5 `isPalindrome` / `isPalindromeWithStreams`: two-pointer O(1)-space version, and a
  `chars()`/`IntStream` version with the same answers (O(n) extra; ship two pointers for
  hot paths / huge inputs, streams for readability). Checks: **23/23**.

Totals: own tests **8/8**, official checks `./mvnw test -Dcheck=all` **79/79**, BUILD SUCCESS.

## Solution

`git checkout solutions/string-drills` then `./mvnw test`.

Reset to the skeleton: `git checkout main -- java/string-drills`.
