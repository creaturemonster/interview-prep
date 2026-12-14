package com.amigoscode.interview.book;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;
    private final StatsService statsService;

    public BookController(BookService bookService, StatsService statsService) {
        this.bookService = bookService;
        this.statsService = statsService;
    }

    // Task 6: pagination + sorting (default page size 10).
    @GetMapping
    public ResponseEntity<Page<Book>> getAllBooks(@PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(bookService.getAllBooks(pageable));
    }

    // Task 1
    @GetMapping("/{id}")
    public ResponseEntity<Book> getBookById(@PathVariable Long id) {
        return ResponseEntity.ok(bookService.getBookById(id));
    }

    // Task 5
    @GetMapping("/search")
    public ResponseEntity<List<Book>> searchBooks(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String authorName) {
        return ResponseEntity.ok(bookService.searchBooks(title, genre, authorName));
    }

    // Task 12
    @GetMapping("/stats")
    public ResponseEntity<BookStatsResponse> getStats() {
        return ResponseEntity.ok(statsService.getStats());
    }

    // Task 2: @Valid triggers the bean-validation annotations on Book.
    @PostMapping
    public ResponseEntity<Book> createBook(@Valid @RequestBody Book book) {
        Book created = bookService.createBook(book);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    // Task 11
    @PutMapping("/{id}")
    public ResponseEntity<Book> updateBook(@PathVariable Long id, @Valid @RequestBody Book book) {
        return ResponseEntity.ok(bookService.updateBook(id, book));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ResponseEntity.noContent().build();
    }

    // Task 13
    @PutMapping("/{bookId}/categories/{categoryId}")
    public ResponseEntity<Book> assignCategory(@PathVariable Long bookId, @PathVariable Long categoryId) {
        return ResponseEntity.ok(bookService.assignCategory(bookId, categoryId));
    }

    @DeleteMapping("/{bookId}/categories/{categoryId}")
    public ResponseEntity<Book> removeCategory(@PathVariable Long bookId, @PathVariable Long categoryId) {
        return ResponseEntity.ok(bookService.removeCategory(bookId, categoryId));
    }
}
