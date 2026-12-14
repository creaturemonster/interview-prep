package com.amigoscode.interview.book;

import java.util.List;

public record BookStatsResponse(List<BookStat> topRated,
                                List<BookStat> mostReviewed,
                                List<GenreStat> averageRatingByGenre) {

    public record BookStat(Long bookId, String title, Double averageRating, Long reviewCount) {
    }

    public record GenreStat(String genre, Double averageRating) {
    }
}
