package com.footballpredictor.repository;

import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserAchievement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {
    List<UserAchievement> findByUser(User user);
    Optional<UserAchievement> findByUserAndAchievementId(User user, Long achievementId);
    boolean existsByUserAndAchievementId(User user, Long achievementId);
}
