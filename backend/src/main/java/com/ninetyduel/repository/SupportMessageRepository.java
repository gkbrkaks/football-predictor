package com.ninetyduel.repository;

import com.ninetyduel.entity.SupportMessage;
import com.ninetyduel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    long countByUserAndCreatedAtAfter(User user, Instant after);
}
