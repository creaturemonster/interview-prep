# Bookstore Management API — Interview Practice

A Spring Boot REST API designed as a **live coding interview practice repository**. Students clone the repo, familiarize themselves with the codebase (~10 min), and then the interviewer assigns tasks from [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) based on the candidate's level.

The codebase is intentionally designed with **working features alongside gaps, bugs, and areas for improvement** — giving interviewers realistic scenarios to test candidates.

## Tech Stack

- **Java 25**
- **Spring Boot 4.0.2**
- **Spring Data JPA**
- **H2 Database** (in-memory)
- **Maven**
- **Lombok**

## Getting Started

### Prerequisites

- Java 25+
- Maven 3.9+

### Run the Application

```bash
./mvnw spring-boot:run
```

The app starts on **http://localhost:8080**.

### Run Tests

```bash
./mvnw clean test
```

### H2 Console

Available at **http://localhost:8080/h2-console**

- JDBC URL: `jdbc:h2:mem:interviewdb`
- Username: `sa`
- Password: *(empty)*

## Domain

### Author (fully working CRUD — reference code)
- `GET    /api/authors`        — List all authors
- `GET    /api/authors/{id}`   — Get author by ID
- `POST   /api/authors`        — Create author
- `PUT    /api/authors/{id}`   — Update author
- `DELETE /api/authors/{id}`   — Delete author

### Book (working but with intentional issues)
- `GET    /api/books`          — List all books
- `POST   /api/books`          — Create book
- `DELETE /api/books/{id}`     — Delete book

### Review (partially implemented)
- `GET    /api/reviews/book/{bookId}` — Get reviews for a book
- `POST   /api/reviews/book/{bookId}` — Create a review for a book

## Project Structure

```
src/main/java/com/amigoscode/interview/
├── InterviewPracticeApplication.java
├── author/          ← Fully working CRUD (reference implementation)
│   ├── Author.java
│   ├── AuthorRepository.java
│   ├── AuthorService.java
│   └── AuthorController.java
├── book/            ← Working but with intentional issues
│   ├── Book.java
│   ├── BookRepository.java
│   ├── BookService.java
│   └── BookController.java
└── review/          ← Partially implemented (intentional gaps)
    ├── Review.java
    ├── ReviewRepository.java
    └── ReviewController.java
```

## Seed Data

The application comes pre-loaded with:
- **5 Authors** — Orwell, Rowling, Lee, Herbert, Austen
- **10 Books** — 2 per author across various genres
- **15 Reviews** — Distributed across the books

## Sample Requests

### Create an Author
```bash
curl -X POST http://localhost:8080/api/authors \
  -H "Content-Type: application/json" \
  -d '{"name": "Stephen King", "bio": "American author of horror and suspense."}'
```

### Create a Book
```bash
curl -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{"title": "The Shining", "isbn": "978-0307743657", "genre": "Horror", "price": 9.99, "publishedDate": "1977-01-28", "author": {"id": 1}}'
```

### Create a Review
```bash
curl -X POST http://localhost:8080/api/reviews/book/1 \
  -H "Content-Type: application/json" \
  -d '{"reviewerName": "Test User", "content": "Great book!", "rating": 5}'
```

## Check Your Work

`checks/` holds the official checks: the worked solution's own tests, one folder per task. They
stay out of `./mvnw test` so they don't give the answers away. Write your own tests first, then:

```bash
./mvnw test -Dcheck=1      # the checks for Task 1 (2, 3, 5 ... 13 for the others)
./mvnw test -Dcheck=all    # every check
```

Tasks 4 (unit tests) and 14 (pick an option) have no checks. The checks start the app on a random
port and call it over HTTP, so they work with your own class design. What they expect, task by
task, is at the end of [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md).

The checks add authors with SQL, not `POST /api/authors`. In the skeleton, once the app has read
an author from JSON, every `POST /api/books` with `"author": {"id": 1}` fails with a 400
(`Cannot construct instance of Author`) until you restart it. Try the two sample requests below in
that order to see it.

## Fix Pass (branch `fix/bookstore-api-tasks`)

All 14 interview tasks implemented. Own tests: `./mvnw test` — 16 tests, all passing.
Official checks: `./mvnw test -Dcheck=all` — 105 check tests, all passing
(per task: 1→5, 2→13, 3→4, 5→14, 6→13, 7→9, 8→16, 9→3, 10→2, 11→9, 12→6, 13→11;
tasks 4 and 14 have no official checks — the tests in `src/test` are their evidence).
Note for this sandbox: the check JVM needs `-DargLine="-Djava.net.preferIPv6Addresses=true"`
because the VM blocks direct IPv4 TCP from JVMs; the checks' HTTP calls then use IPv6 loopback.

- **Task 1** — `BookService.getBookById(Long)` (throws `ResourceNotFoundException`) + `GET /api/books/{id}`; 200 with the book, 404 when missing.
- **Task 2** — `spring-boot-starter-validation` added; `@NotBlank` title/isbn, `@NotNull @Positive` price on `Book`, `@Valid` on create/update; rejections are 400 naming the field and save nothing.
- **Task 3** — `AuthorService.deleteAuthor` checks for books inside a transaction and throws a 409 Conflict ("author has books"); never a 500. Authors without books still delete with 204.
- **Task 4** — `BookServiceTest` (Mockito `@Mock`/`@InjectMocks`): getAllBooks, createBook, deleteBook (verifies `deleteById`), getBookById found/missing.
- **Task 5** — `GET /api/books/search?title=&genre=&authorName=`; blank counts as missing; title/authorName partial + case-insensitive; genre exact; `%`/`_` escaped and matched literally (`ESCAPE '\'`); filters AND together.
- **Task 6** — `GET /api/books` and `GET /api/reviews/book/{bookId}` take `page`/`size`/`sort` and return a Spring `Page` (default size 10); an unknown sort field is a 400.
- **Task 7** — `GlobalExceptionHandler` (`@RestControllerAdvice`) + `ErrorResponse{timestamp,status,message,path}` for every error: 404 not-found (incl. unknown URLs), 400 validation/malformed JSON/path type mismatch/bad sort, 405 wrong method, 409 conflict, 500 fallback. Messages are written in the handler — exception messages, class names and stack traces never reach clients (`server.error` includes are off too).
- **Task 8** — `ReviewService` holds the logic; `ReviewRequest` DTO (no `id` field, so a client-sent id is ignored; `@NotBlank reviewerName`, `@NotNull @Min(1) @Max(5) rating`) and flat `ReviewResponse` DTO (no circular references); `ReviewController` has only a `ReviewService` field.
- **Task 9** — `BookControllerIntegrationTest` (`@SpringBootTest` + MockMvc, real context): GET list 200 + JSON shape, POST 201, DELETE 204, plus by-id and validation cases. (Spring Boot 4 note: MockMvc support moved to `spring-boot-starter-webmvc-test` / `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.)
- **Task 10** — N+1 fixed with `@EntityGraph(attributePaths = {"author", "reviews", "categories"})` on the book repository reads: listing costs a constant number of SQL statements regardless of book/author counts (verified by check 10 with Hibernate statistics). Categories are a `Set`, so fetch-joining them with the reviews list cannot hit a multiple-bag-fetch failure.
- **Task 11** — `@EnableCaching` with the default in-memory cache; `getBookById`, the book list and each book page (keyed by `Pageable`, so page/size/sort cache separately) are `@Cacheable`. Every write evicts all book caches: book create/update/delete, review create, author create/update/delete (a rename shows on cached books immediately), category assign/remove. Adds `PUT /api/books/{id}` (same body as POST, 200). Trade-off: the in-memory cache is per-node and lost on restart — fine for one instance; a multi-instance deployment should use Redis (shared, TTL/eviction coordination) at the cost of network latency, serialization, and one more system to run.
- **Task 12** — `GET /api/books/stats` via `StatsService` + JPQL aggregates returns `{topRated (top 5 by average rating), mostReviewed (by review count), averageRatingByGenre}`, each book entry carrying `bookId`, `title`, `averageRating`, `reviewCount`.
- **Task 13** — `Category` entity (id, name, description) with a Book-owned many-to-many (`book_categories` join table); CRUD at `/api/categories` (201 create, 204 delete, 404 unknown); `PUT`/`DELETE /api/books/{bookId}/categories/{categoryId}` assign/remove (404 for unknown book/category, assigning twice keeps one link); deleting a category unlinks it from its books first; category JSON never contains `books`, book JSON lists `categories`. Five categories are seeded in `data.sql`.
- **Task 14 (rate limiting option)** — `RateLimitFilter` (`OncePerRequestFilter`): per-client sliding window, 100 requests/minute by default (`app.rate-limit.max-requests` / `window-seconds`), answering 429 with the standard error body. A client is identified by the `X-Client-Id` header — in production a gateway/API-key layer supplies that stable identity; requests without a client identity are not counted by this filter and anonymous traffic is limited at the edge. Evidence: `RateLimitFilterTest` (100 allowed, 101st is 429, per-client isolation, window slides) and `RateLimitHttpTest` (429 + error shape over HTTP with a shrunken limit). **Distributed trade-off:** the counters live in a `ConcurrentHashMap` in one JVM, so with N instances behind a load balancer a client effectively gets N× the limit and counts reset on deploy. A real deployment needs shared state — e.g. a Redis-backed token bucket (Bucket4j + Redis, or a gateway rate-limit filter) — which buys one global limit at the cost of a network round-trip per request, Redis availability becoming a dependency of every call, and harder questions about clock skew and fail-open vs fail-closed when the store is down.

## Solution

`git checkout solutions/bookstore-api` then `./mvnw test`. `SOLUTION.md` on that branch explains
each task, the choices made where a task is open, and the trade-off questions.

Reset to the skeleton: `git checkout main -- java/bookstore-api`.

## Interview Tasks

See [`INTERVIEW_TASKS.md`](INTERVIEW_TASKS.md) for the full task list organized by level (Junior / Mid / Senior).
