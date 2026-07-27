package com.footballpredictor.repository;

import com.footballpredictor.entity.CreditTransaction;
import com.footballpredictor.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditTransactionRepository extends JpaRepository<CreditTransaction, Long> {

    Page<CreditTransaction> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);
}
