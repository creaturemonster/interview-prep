package com.amigoscode.interview.book;

import com.amigoscode.interview.review.ReviewRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Task 12: bookstore analytics built from JPQL aggregate queries over reviews. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    private final ReviewRepository reviewRepository;

    public StatsService(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    public BookStatsResponse getStats() {
        List<BookStatsResponse.BookStat> topRated = reviewRepository.topRated(PageRequest.of(0, 5)).stream()
                .map(row -> new BookStatsResponse.BookStat(
                        (Long) row[0], (String) row[1], (Double) row[2], (Long) row[3]))
                .toList();
        List<BookStatsResponse.BookStat> mostReviewed = reviewRepository.mostReviewed().stream()
                .map(row -> new BookStatsResponse.BookStat(
                        (Long) row[0], (String) row[1], (Double) row[2], (Long) row[3]))
                .toList();
        List<BookStatsResponse.GenreStat> byGenre = reviewRepository.averageRatingByGenre().stream()
                .map(row -> new BookStatsResponse.GenreStat((String) row[0], (Double) row[1]))
                .toList();
        return new BookStatsResponse(topRated, mostReviewed, byGenre);
    }
}
