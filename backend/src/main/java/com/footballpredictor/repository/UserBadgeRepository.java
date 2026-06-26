package com.footballpredictor.repository;

import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserBadge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserBadgeRepository extends JpaRepository<UserBadge, Long> {
    List<UserBadge> findByUser(User user);
    boolean existsByUserAndBadgeId(User user, Long badgeId);
}
