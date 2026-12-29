package com.ninetyduel.service;

import com.ninetyduel.entity.*;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GamificationService {

    /** XP for making a coupon; only the first {@link #DAILY_COUPON_XP_LIMIT} coupons of a day count. */
    public static final int XP_PER_COUPON = 10;
    public static final int DAILY_COUPON_XP_LIMIT = 5;
    /** XP for every correctly predicted match, even if the coupon loses. */
    public static final int XP_PER_CORRECT_SELECTION = 5;
    /** Winning coupon: base + per match, capped. */
    public static final int XP_WON_COUPON_BASE = 20;
    public static final int XP_WON_COUPON_PER_MATCH = 10;
    public static final int XP_WON_COUPON_MAX = 100;
    public static final int MAX_LEVEL = 100;
    /** Total XP needed for level L is LEVEL_XP_FACTOR x (L-1)^2: level 10 = 810 XP, level 100 = 98,010 XP. */
    public static final int LEVEL_XP_FACTOR = 10;
    private static final java.time.ZoneId GAME_ZONE = java.time.ZoneId.of("Europe/Istanbul");

    private final CouponRepository couponRepository;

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

    /** Coupon submitted: counts as a prediction and gives XP for the first coupons of the day. */
    @Transactional
    public void onCouponSubmitted(User user) {
        onPredictionSubmitted(user);
        UserStats counters = getOrCreateStats(user);
        counters.setCouponsSubmitted(counters.getCouponsSubmitted() + 1);
        userStatsRepository.save(counters);
        java.time.Instant dayStart = java.time.LocalDate.now(GAME_ZONE).atStartOfDay(GAME_ZONE).toInstant();
        if (couponRepository.countByUserAndCreatedAtGreaterThanEqual(user, dayStart) <= DAILY_COUPON_XP_LIMIT) {
            addXp(user, XP_PER_COUPON);
        }
    }

    /** One match of a coupon predicted correctly (also when the coupon loses on another match). */
    @Transactional
    public void onSelectionCorrect(User user) {
        addXp(user, XP_PER_CORRECT_SELECTION);
    }

    /** All-time profile counters: one settled selection of a coupon. */
    @Transactional
    public void recordSelectionResult(User user, com.ninetyduel.enums.SettlementResult result) {
        if (result == null || result == com.ninetyduel.enums.SettlementResult.VOID
                || result == com.ninetyduel.enums.SettlementResult.PUSH) {
            return;
        }
        UserStats stats = getOrCreateStats(user);
        if (result.isWinning()) {
            stats.setSelectionsWon(stats.getSelectionsWon() + 1);
        } else {
            stats.setSelectionsLost(stats.getSelectionsLost() + 1);
        }
        userStatsRepository.save(stats);
    }

    /** All-time profile counters: a coupon finished as won (with its effective odds) or lost. */
    @Transactional
    public void recordCouponResult(User user, boolean won, java.math.BigDecimal odds) {
        UserStats stats = getOrCreateStats(user);
        if (won) {
            stats.setCouponsWon(stats.getCouponsWon() + 1);
            if (odds != null) {
                java.math.BigDecimal sum = stats.getWonOddsSum() != null ? stats.getWonOddsSum() : java.math.BigDecimal.ZERO;
                stats.setWonOddsSum(sum.add(odds.setScale(2, java.math.RoundingMode.HALF_UP)));
                stats.setWonOddsCount(stats.getWonOddsCount() + 1);
            }
        } else {
            stats.setCouponsLost(stats.getCouponsLost() + 1);
        }
        userStatsRepository.save(stats);
    }

    public static int wonCouponXp(int matchCount) {
        return Math.min(XP_WON_COUPON_MAX, XP_WON_COUPON_BASE + XP_WON_COUPON_PER_MATCH * matchCount);
    }

    /** Level for a total XP: 1 + floor(sqrt(xp / factor)), at most {@link #MAX_LEVEL}. */
    public static int levelFor(int xp) {
        int level = 1 + (int) Math.floor(Math.sqrt(Math.max(0, xp) / (double) LEVEL_XP_FACTOR));
        return Math.min(MAX_LEVEL, level);
    }

    /** Total XP at which a level starts. */
    public static int xpForLevel(int level) {
        int l = Math.max(1, Math.min(MAX_LEVEL, level));
        return LEVEL_XP_FACTOR * (l - 1) * (l - 1);
    }

    /**
     * Coupon finished. Ranking points are tracked in the stats; XP does not depend on them (high odds would
     * otherwise give millions of XP): a won coupon gives a fixed amount by its number of matches.
     */
    @Transactional
    public void onPredictionScored(User user, int points, boolean exactScore, boolean correct, int matchCount) {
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
        }
        if (correct) {
            addXp(user, wonCouponXp(matchCount));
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
        user.setLevel(levelFor(user.getXp()));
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
