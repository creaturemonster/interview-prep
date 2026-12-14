package com.amigoscode.interview.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByBookId(Long bookId);

    Page<Review> findByBookId(Long bookId, Pageable pageable);

    // Task 12 aggregates. Row shape: bookId, title, averageRating, reviewCount.
    @Query("""
            SELECT b.id, b.title, AVG(r.rating), COUNT(r)
            FROM Review r JOIN r.book b
            GROUP BY b.id, b.title
            ORDER BY AVG(r.rating) DESC, COUNT(r) DESC, b.id ASC
            """)
    List<Object[]> topRated(Pageable pageable);

    @Query("""
            SELECT b.id, b.title, AVG(r.rating), COUNT(r)
            FROM Review r JOIN r.book b
            GROUP BY b.id, b.title
            ORDER BY COUNT(r) DESC, AVG(r.rating) DESC, b.id ASC
            """)
    List<Object[]> mostReviewed();

    // Row shape: genre, averageRating.
    @Query("""
            SELECT b.genre, AVG(r.rating)
            FROM Review r JOIN r.book b
            GROUP BY b.genre
            ORDER BY b.genre ASC
            """)
    List<Object[]> averageRatingByGenre();
}
