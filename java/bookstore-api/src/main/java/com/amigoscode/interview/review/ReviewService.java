package com.amigoscode.interview.review;

import com.amigoscode.interview.book.Book;
import com.amigoscode.interview.book.BookRepository;
import com.amigoscode.interview.common.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Task 8: all review business logic lives here; the controller only delegates. */
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookRepository bookRepository;

    public ReviewService(ReviewRepository reviewRepository, BookRepository bookRepository) {
        this.reviewRepository = reviewRepository;
        this.bookRepository = bookRepository;
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getReviewsByBookId(Long bookId, Pageable pageable) {
        return reviewRepository.findByBookId(bookId, pageable).map(ReviewResponse::from);
    }

    // Task 11: a new review changes what a cached book shows, so book caches are evicted.
    @Caching(evict = {
            @CacheEvict(value = "books", allEntries = true),
            @CacheEvict(value = "bookPages", allEntries = true),
            @CacheEvict(value = "bookById", allEntries = true)})
    @Transactional
    public ReviewResponse createReview(Long bookId, ReviewRequest request) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
        Review review = new Review();
        review.setReviewerName(request.reviewerName());
        review.setContent(request.content());
        review.setRating(request.rating());
        review.setBook(book);
        review.setCreatedAt(LocalDateTime.now());
        return ReviewResponse.from(reviewRepository.save(review));
    }
}
