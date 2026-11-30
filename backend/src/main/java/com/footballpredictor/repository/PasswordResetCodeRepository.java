package com.footballpredictor.repository;

import com.footballpredictor.entity.PasswordResetCode;
import com.footballpredictor.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    Optional<PasswordResetCode> findFirstByUserOrderByCreatedAtDesc(User user);

    long countByUserAndCreatedAtAfter(User user, Instant since);

    @Modifying
    @Query("UPDATE PasswordResetCode c SET c.usedAt = :now WHERE c.user = :user AND c.usedAt IS NULL")
    int invalidateAll(@Param("user") User user, @Param("now") Instant now);
}
