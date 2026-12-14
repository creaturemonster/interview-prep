package com.amigoscode.interview.review;

import java.time.LocalDateTime;

/** Task 8: outgoing review data — flat fields only, no book/review graph, so no circular references. */
public record ReviewResponse(Long id, String reviewerName, String content, Integer rating,
                             LocalDateTime createdAt, Long bookId) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getReviewerName(),
                review.getContent(),
                review.getRating(),
                review.getCreatedAt(),
                review.getBook() == null ? null : review.getBook().getId());
    }
}
