package com.footballpredictor.service;

import com.footballpredictor.entity.*;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WeeklyBonusService {

    public static final int WEEKLY_BONUS_POINTS = 5;

    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;
    private final WeeklyBonusClaimRepository weeklyBonusClaimRepository;
    private final PeriodScoreService periodScoreService;
    private final UserStatsRepository userStatsRepository;
    private final NotificationService notificationService;
    private final GamificationService gamificationService;

    @Transactional
    public void checkAndAward(User user, Match finishedMatch) {
        if (finishedMatch.getSeason() == null || finishedMatch.getMatchWeek() == null) {
            return;
        }

        Season season = finishedMatch.getSeason();
        int matchWeek = finishedMatch.getMatchWeek();

        if (weeklyBonusClaimRepository.existsByUserAndSeasonAndMatchWeek(user, season, matchWeek)) {
            return;
        }

        List<Match> weekMatches = matchRepository
                .findBySeasonIdAndMatchWeekAndStatus(season.getId(), matchWeek,
                        com.footballpredictor.enums.MatchStatus.FINISHED);

        if (weekMatches.isEmpty()) {
            return;
        }

        long totalWeekMatches = matchRepository.countBySeasonIdAndMatchWeek(season.getId(), matchWeek);
        if (weekMatches.size() < totalWeekMatches) {
            return;
        }

        long userPredictions = predictionRepository
                .countByUserAndMatchSeasonIdAndMatchMatchWeekAndSubmittedTrue(
                        user, season.getId(), matchWeek);

        if (userPredictions < totalWeekMatches) {
            return;
        }

        weeklyBonusClaimRepository.save(WeeklyBonusClaim.builder()
                .user(user)
                .season(season)
                .matchWeek(matchWeek)
                .bonusPoints(WEEKLY_BONUS_POINTS)
                .build());

        periodScoreService.addPoints(user, WEEKLY_BONUS_POINTS, finishedMatch.getUpdatedAt());

        UserStats stats = userStatsRepository.findById(user.getId()).orElseGet(() ->
                userStatsRepository.save(UserStats.builder().user(user).build()));
        stats.setWeeklyBonuses(stats.getWeeklyBonuses() + 1);
        userStatsRepository.save(stats);

        notificationService.notify(user, NotificationType.WEEKLY_BONUS,
                "Haftalık Bonus!",
                "Bu haftanın tüm maçlarını tahmin ettin. +" + WEEKLY_BONUS_POINTS + " bonus puan kazandın.",
                null);

        gamificationService.onWeeklyBonus(user);
    }
}
