package com.footballpredictor.service;

import com.footballpredictor.entity.*;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GamificationService {

    private static final int XP_PER_POINT = 2;

    private final UserRepository userRepository;
    private final UserStatsRepository userStatsRepository;
    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final BadgeRepository badgeRepository;
    private final UserBadgeRepository userBadgeRepository;
    private final NotificationService notificationService;

    @Transactional
    public void onPredictionSubmitted(User user) {
        UserStats stats = getOrCreateStats(user);
        stats.setTotalPredictions(stats.getTotalPredictions() + 1);
        userStatsRepository.save(stats);
        grantAchievement(user, "FIRST_PREDICTION", stats.getTotalPredictions());
    }

    @Transactional
    public void onPredictionScored(User user, int points, boolean exactScore, boolean correct) {
        UserStats stats = getOrCreateStats(user);

        if (correct) {
            stats.setCorrectPredictions(stats.getCorrectPredictions() + 1);
            stats.setCurrentStreak(stats.getCurrentStreak() + 1);
            if (stats.getCurrentStreak() > stats.getBestStreak()) {
                stats.setBestStreak(stats.getCurrentStreak());
            }
        } else {
            stats.setCurrentStreak(0);
        }

        if (exactScore) {
            stats.setExactScorePredictions(stats.getExactScorePredictions() + 1);
        }

        if (points > 0) {
            stats.setTotalPointsEarned(stats.getTotalPointsEarned() + points);
            addXp(user, points * XP_PER_POINT);
        }

        userStatsRepository.save(stats);

        grantAchievement(user, "TEN_CORRECT", stats.getCorrectPredictions());
        grantAchievement(user, "EXACT_SCORE_MASTER", stats.getExactScorePredictions());
        grantAchievement(user, "STREAK_FIVE", stats.getBestStreak());

        if (stats.getTotalPredictions() >= 50) {
            grantBadge(user, "PREDICTOR");
        }
        if (stats.getCorrectPredictions() >= 100) {
            grantBadge(user, "ORACLE");
        }
        if (stats.getBestStreak() >= 10) {
            grantBadge(user, "STREAK_KING");
        }
    }

    @Transactional
    public void onLeagueCreated(User user) {
        grantAchievement(user, "LEAGUE_FOUNDER", 1);
    }

    @Transactional
    public void onFriendAccepted(User user, int friendCount) {
        grantAchievement(user, "SOCIAL_BUTTERFLY", friendCount);
    }

    @Transactional
    public void onUserRegistered(User user) {
        grantBadge(user, "ROOKIE");
    }

    @Transactional
    public void onWeeklyBonus(User user) {
        UserStats stats = getOrCreateStats(user);
        grantAchievement(user, "WEEKLY_PERFECT", stats.getWeeklyBonuses());
    }

    private void addXp(User user, int xp) {
        user.setXp(user.getXp() + xp);
        user.setLevel(1 + user.getXp() / 100);
        userRepository.save(user);
    }

    private void grantAchievement(User user, String code, int currentValue) {
        achievementRepository.findByCode(code).ifPresent(achievement -> {
            if (currentValue < achievement.getThreshold()) {
                return;
            }
            if (userAchievementRepository.existsByUserAndAchievementId(user, achievement.getId())) {
                return;
            }
            userAchievementRepository.save(UserAchievement.builder()
                    .user(user)
                    .achievement(achievement)
                    .build());
            addXp(user, achievement.getXpReward());
            notificationService.notify(user, NotificationType.ACHIEVEMENT,
                    "Başarım Kazandın!",
                    achievement.getName() + ": " + achievement.getDescription(),
                    "{\"achievementCode\":\"" + code + "\"}");
        });
    }

    private void grantBadge(User user, String code) {
        badgeRepository.findByCode(code).ifPresent(badge -> {
            if (userBadgeRepository.existsByUserAndBadgeId(user, badge.getId())) {
                return;
            }
            userBadgeRepository.save(UserBadge.builder()
                    .user(user)
                    .badge(badge)
                    .build());
        });
    }

    private UserStats getOrCreateStats(User user) {
        return userStatsRepository.findById(user.getId())
                .orElseGet(() -> userStatsRepository.save(UserStats.builder().user(user).build()));
    }
}
