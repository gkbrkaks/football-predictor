package com.ninetyduel.repository;

import com.ninetyduel.entity.CreditTransaction;
import com.ninetyduel.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditTransactionRepository extends JpaRepository<CreditTransaction, Long> {

    Page<CreditTransaction> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);
}
