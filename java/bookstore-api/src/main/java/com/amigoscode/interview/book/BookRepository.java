package com.amigoscode.interview.book;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    // Task 10: the entity graph fetch-joins author, reviews and categories in the same query,
    // so listing books costs a constant number of SQL statements (no 1 + N lazy loads).
    @Override
    @EntityGraph(attributePaths = {"author", "reviews", "categories"})
    List<Book> findAll();

    @Override
    @EntityGraph(attributePaths = {"author", "reviews", "categories"})
    Page<Book> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"author", "reviews", "categories"})
    Optional<Book> findById(Long id);

    // Task 5: blank parameters are normalised to null by the service; % and _ in the input are
    // escaped there and matched literally via ESCAPE '\'. Genre is an exact match.
    @EntityGraph(attributePaths = {"author", "reviews", "categories"})
    @Query("""
            SELECT DISTINCT b FROM Book b LEFT JOIN b.author a
            WHERE (:title IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :title, '%')) ESCAPE '\\')
              AND (:genre IS NULL OR b.genre = :genre)
              AND (:authorName IS NULL OR LOWER(a.name) LIKE LOWER(CONCAT('%', :authorName, '%')) ESCAPE '\\')
            """)
    List<Book> search(@Param("title") String title,
                      @Param("genre") String genre,
                      @Param("authorName") String authorName);
}
