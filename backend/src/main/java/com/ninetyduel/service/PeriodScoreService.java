package com.ninetyduel.service;

import com.ninetyduel.entity.League;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserScore;
import com.ninetyduel.enums.PeriodType;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.UserScoreRepository;
import com.ninetyduel.util.PeriodKeyUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PeriodScoreService {

    private final UserScoreRepository userScoreRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final LeaderboardService leaderboardService;

    @Transactional
    public void addPoints(User user, int points, Instant scoredAt) {
        if (points <= 0) {
            return;
        }

        String weekKey = PeriodKeyUtil.weekKey(scoredAt);
        String monthKey = PeriodKeyUtil.monthKey(scoredAt);

        leagueMemberRepository.findByUser(user).forEach(member -> {
            League league = member.getLeague();
            addPoints(user, league, PeriodType.ALL_TIME, "", points);
            addPoints(user, league, PeriodType.WEEKLY, weekKey, points);
            addPoints(user, league, PeriodType.MONTHLY, monthKey, points);
        });
    }

    @Transactional
    public void addPointsForLeague(User user, League league, int points, Instant scoredAt) {
        if (points <= 0) {
            return;
        }
        String weekKey = PeriodKeyUtil.weekKey(scoredAt);
        String monthKey = PeriodKeyUtil.monthKey(scoredAt);
        addPoints(user, league, PeriodType.ALL_TIME, "", points);
        addPoints(user, league, PeriodType.WEEKLY, weekKey, points);
        addPoints(user, league, PeriodType.MONTHLY, monthKey, points);
        leaderboardService.recalculateRanks(league.getId(), PeriodType.ALL_TIME, "");
        leaderboardService.recalculateRanks(league.getId(), PeriodType.WEEKLY, weekKey);
        leaderboardService.recalculateRanks(league.getId(), PeriodType.MONTHLY, monthKey);
    }

    @Transactional
    public void recalculateRanksForUserLeagues(User user) {
        leagueMemberRepository.findByUser(user).forEach(member -> {
            League league = member.getLeague();
            leaderboardService.recalculateRanks(league.getId(), PeriodType.ALL_TIME, "");
            leaderboardService.recalculateRanks(league.getId(), PeriodType.WEEKLY,
                    PeriodKeyUtil.weekKey(Instant.now()));
            leaderboardService.recalculateRanks(league.getId(), PeriodType.MONTHLY,
                    PeriodKeyUtil.monthKey(Instant.now()));
        });
    }

    @Transactional
    public void ensureLeagueScores(User user, League league) {
        ensureScore(user, league, PeriodType.ALL_TIME, "");
        ensureScore(user, league, PeriodType.WEEKLY, PeriodKeyUtil.weekKey(Instant.now()));
        ensureScore(user, league, PeriodType.MONTHLY, PeriodKeyUtil.monthKey(Instant.now()));
    }

    private void addPoints(User user, League league, PeriodType periodType, String periodKey, int points) {
        UserScore score = ensureScore(user, league, periodType, periodKey);
        score.setTotalPoints(score.getTotalPoints() + points);
        userScoreRepository.save(score);
    }

    private UserScore ensureScore(User user, League league, PeriodType periodType, String periodKey) {
        return userScoreRepository
                .findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
                        user.getId(), league.getId(), periodType, periodKey)
                .orElseGet(() -> userScoreRepository.save(UserScore.builder()
                        .user(user)
                        .league(league)
                        .periodType(periodType)
                        .periodKey(periodKey)
                        .totalPoints(0)
                        .build()));
    }
}
