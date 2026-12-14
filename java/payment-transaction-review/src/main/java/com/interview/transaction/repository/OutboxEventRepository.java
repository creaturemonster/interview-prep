package com.interview.transaction.repository;

import com.interview.transaction.domain.OutboxEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

  List<OutboxEvent> findTop50ByPublishedFalseOrderByIdAsc();
}
