package com.amigoscode.interview.todo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TodoRepository extends JpaRepository<Todo, Long> {

    @Query(value = "SELECT DISTINCT t FROM Todo t LEFT JOIN FETCH t.user LEFT JOIN FETCH t.comments "
            + "WHERE (:completed IS NULL OR t.completed = :completed) "
            + "AND (:priority IS NULL OR t.priority = :priority) "
            + "AND (:userId IS NULL OR t.user.id = :userId) "
            + "AND (:search IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :search, '%'))) "
            + "ORDER BY t.id ASC",
            countQuery = "SELECT COUNT(DISTINCT t) FROM Todo t "
            + "WHERE (:completed IS NULL OR t.completed = :completed) "
            + "AND (:priority IS NULL OR t.priority = :priority) "
            + "AND (:userId IS NULL OR t.user.id = :userId) "
            + "AND (:search IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Todo> search(@Param("completed") Boolean completed,
                      @Param("priority") Priority priority,
                      @Param("userId") Long userId,
                      @Param("search") String search,
                      Pageable pageable);

    @Query("SELECT DISTINCT t FROM Todo t LEFT JOIN FETCH t.user LEFT JOIN FETCH t.comments ORDER BY t.id ASC")
    List<Todo> findAllWithDetails();

    @Query("SELECT DISTINCT t FROM Todo t LEFT JOIN FETCH t.user LEFT JOIN FETCH t.comments "
            + "WHERE t.completed = false AND t.dueDate IS NOT NULL AND t.dueDate < :today ORDER BY t.id ASC")
    List<Todo> findOverdue(@Param("today") LocalDate today);

    @Query("SELECT DISTINCT t FROM Todo t LEFT JOIN FETCH t.user LEFT JOIN FETCH t.comments "
            + "WHERE t.completed = false AND t.dueDate IS NOT NULL AND t.dueDate >= :from AND t.dueDate <= :to ORDER BY t.id ASC")
    List<Todo> findUpcoming(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
