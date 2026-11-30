package com.ninetyduel.repository;

import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserBadge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserBadgeRepository extends JpaRepository<UserBadge, Long> {
    List<UserBadge> findByUser(User user);
    boolean existsByUserAndBadgeId(User user, Long badgeId);
}
