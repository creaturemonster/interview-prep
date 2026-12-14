package com.amigoscode.interview.book;

import com.amigoscode.interview.category.Category;
import com.amigoscode.interview.category.CategoryRepository;
import com.amigoscode.interview.common.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BookService {

    static final String[] BOOK_CACHES = {"books", "bookPages", "bookById"};

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;

    public BookService(BookRepository bookRepository, CategoryRepository categoryRepository) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
    }

    // Task 10 fix: the repository fetch-joins author/reviews/categories (see BookRepository),
    // so this no longer triggers one lazy query per book.
    // Task 11: results are cached; every write below evicts all book caches.
    @Cacheable(value = "books", key = "'all'")
    @Transactional(readOnly = true)
    public List<Book> getAllBooks() {
        return bookRepository.findAll();
    }

    @Cacheable(value = "bookPages", key = "#pageable")
    @Transactional(readOnly = true)
    public Page<Book> getAllBooks(Pageable pageable) {
        return bookRepository.findAll(pageable);
    }

    // Task 1
    @Cacheable(value = "bookById", key = "#id")
    @Transactional(readOnly = true)
    public Book getBookById(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
    }

    // Task 5
    @Transactional(readOnly = true)
    public List<Book> searchBooks(String title, String genre, String authorName) {
        return bookRepository.search(
                escapeLike(blankToNull(title)),
                blankToNull(genre),
                escapeLike(blankToNull(authorName)));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Escape LIKE wildcards so % and _ in user input match literally (query uses ESCAPE '\'). */
    private static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    public Book createBook(Book book) {
        book.setId(null);
        return bookRepository.save(book);
    }

    // Task 11: PUT update with the same body as POST.
    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    @Transactional
    public Book updateBook(Long id, Book updated) {
        Book existing = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
        existing.setTitle(updated.getTitle());
        existing.setIsbn(updated.getIsbn());
        existing.setGenre(updated.getGenre());
        existing.setPrice(updated.getPrice());
        existing.setPublishedDate(updated.getPublishedDate());
        if (updated.getAuthor() != null) {
            existing.setAuthor(updated.getAuthor());
        }
        return bookRepository.save(existing);
    }

    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    public void deleteBook(Long id) {
        bookRepository.deleteById(id);
    }

    // Task 13: assign / remove a category.
    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    @Transactional
    public Book assignCategory(Long bookId, Long categoryId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        book.getCategories().add(category);
        return bookRepository.save(book);
    }

    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    @Transactional
    public Book removeCategory(Long bookId, Long categoryId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        book.getCategories().remove(category);
        return bookRepository.save(book);
    }
}
