package com.footballpredictor.service;

import com.footballpredictor.dto.response.*;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserStatsRepository userStatsRepository;
    private final UserScoreRepository userScoreRepository;
    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final UserBadgeRepository userBadgeRepository;
    private final PredictionRepository predictionRepository;

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(User user) {
        User fresh = userRepository.findById(user.getId()).orElseThrow();
        UserStats stats = userStatsRepository.findById(user.getId())
                .orElse(UserStats.builder().user(fresh).build());

        int totalPoints = userScoreRepository
                .findGlobalAllTimeByUserId(fresh.getId(), fresh.getLeague().getId())
                .map(UserScore::getTotalPoints)
                .orElse(0);
        Integer rank = userScoreRepository
                .findGlobalAllTimeByUserId(fresh.getId(), fresh.getLeague().getId())
                .map(userScoreRepository::liveRank)
                .orElse(null);

        return UserProfileResponse.builder()
                .id(fresh.getId())
                .username(fresh.getUsername())
                .email(fresh.getEmail())
                .avatarUrl(fresh.getAvatarUrl())
                .xp(fresh.getXp())
                .level(fresh.getLevel())
                .totalPoints(totalPoints)
                .rank(rank)
                .stats(toStatsResponse(stats))
                .achievements(getAchievements(fresh))
                .badges(getBadges(fresh))
                .memberSince(fresh.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PredictionResponse> getPredictionHistory(User user) {
        return predictionRepository.findByUserOrderByCreatedAtDesc(user).stream()
                .map(this::toPredictionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserStatsResponse getStats(User user) {
        UserStats stats = userStatsRepository.findById(user.getId())
                .orElse(UserStats.builder().user(user).build());
        return toStatsResponse(stats);
    }

    private List<AchievementResponse> getAchievements(User user) {
        Map<Long, UserAchievement> earned = userAchievementRepository.findByUser(user).stream()
                .collect(Collectors.toMap(ua -> ua.getAchievement().getId(), ua -> ua));

        return achievementRepository.findAll().stream()
                .map(a -> {
                    UserAchievement ua = earned.get(a.getId());
                    return AchievementResponse.builder()
                            .id(a.getId())
                            .code(a.getCode())
                            .name(a.getName())
                            .description(a.getDescription())
                            .category(a.getCategory().name())
                            .xpReward(a.getXpReward())
                            .icon(a.getIcon())
                            .earned(ua != null)
                            .earnedAt(ua != null ? ua.getEarnedAt() : null)
                            .build();
                })
                .toList();
    }

    private List<BadgeResponse> getBadges(User user) {
        return userBadgeRepository.findByUser(user).stream()
                .map(ub -> BadgeResponse.builder()
                        .id(ub.getBadge().getId())
                        .code(ub.getBadge().getCode())
                        .name(ub.getBadge().getName())
                        .description(ub.getBadge().getDescription())
                        .tier(ub.getBadge().getTier().name())
                        .icon(ub.getBadge().getIcon())
                        .earnedAt(ub.getEarnedAt())
                        .build())
                .toList();
    }

    private UserStatsResponse toStatsResponse(UserStats stats) {
        return UserStatsResponse.builder()
                .totalPredictions(stats.getTotalPredictions())
                .correctPredictions(stats.getCorrectPredictions())
                .exactScorePredictions(stats.getExactScorePredictions())
                .totalPointsEarned(stats.getTotalPointsEarned())
                .currentStreak(stats.getCurrentStreak())
                .bestStreak(stats.getBestStreak())
                .weeklyBonuses(stats.getWeeklyBonuses())
                .accuracyRate(Math.round(stats.getAccuracyRate() * 10.0) / 10.0)
                .build();
    }

    private PredictionResponse toPredictionResponse(Prediction prediction) {
        Match match = prediction.getMatch();
        return PredictionResponse.builder()
                .id(prediction.getId())
                .matchId(match.getId())
                .homeTeam(match.getHomeTeam())
                .awayTeam(match.getAwayTeam())
                .pick(prediction.getPick())
                .predictedHomeScore(prediction.getPredictedHomeScore())
                .predictedAwayScore(prediction.getPredictedAwayScore())
                .matchHomeScore(match.getHomeScore())
                .matchAwayScore(match.getAwayScore())
                .matchResult(match.getResult())
                .points(prediction.getPoints())
                .submitted(prediction.isSubmitted())
                .scored(prediction.isScored())
                .locked(prediction.isLocked())
                .createdAt(prediction.getCreatedAt())
                .build();
    }
}
