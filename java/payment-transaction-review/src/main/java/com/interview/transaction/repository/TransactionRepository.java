package com.interview.transaction.repository;

import com.interview.transaction.domain.Transaction;
import com.interview.transaction.domain.TransactionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

  Optional<Transaction> findByIdAndMerchantId(Long id, String merchantId);

  Optional<Transaction> findByMerchantIdAndReference(String merchantId, String reference);

  List<Transaction> findByMerchantId(String merchantId, Pageable pageable);

  List<Transaction> findByMerchantIdAndStatus(String merchantId, TransactionStatus status,
      Pageable pageable);

  List<Transaction> findByMerchantIdAndReferenceContainingIgnoreCaseOrderByCreatedAtDescIdDesc(
      String merchantId, String reference);
}
