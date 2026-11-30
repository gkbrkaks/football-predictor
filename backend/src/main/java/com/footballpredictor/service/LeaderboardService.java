package com.footballpredictor.service;

import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.dto.response.LeaderboardMeResponse;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.repository.UserScoreRepository;
import com.footballpredictor.util.PeriodKeyUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private final UserScoreRepository userScoreRepository;
    private final GlobalLeagueService globalLeagueService;
    private final com.footballpredictor.service.premium.PremiumBadgeService premiumBadgeService;
    private final com.footballpredictor.repository.LeagueMemberRepository leagueMemberRepository;

    /** A private league's ranking is for its members only. */
    @Transactional(readOnly = true)
    public void assertCanView(User viewer, Long leagueId) {
        League league = globalLeagueService.resolveLeague(leagueId);
        if (league.getLeagueType() == com.footballpredictor.enums.LeagueType.PRIVATE
                && (viewer == null || !leagueMemberRepository.existsByLeagueAndUser(league, viewer))) {
            throw new com.footballpredictor.exception.ApiException("Bu ligin üyesi değilsin",
                    org.springframework.http.HttpStatus.FORBIDDEN);
        }
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> getLeaderboard() {
        return getLeaderboard(null, PeriodType.ALL_TIME, "");
    }

    /** The leaderboard shows the top 100; everyone else sees their own rank via {@link #getMyRank}. */
    public static final int TOP_LIMIT = 100;

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> getLeaderboard(Long leagueId, PeriodType periodType, String periodKey) {
        League league = globalLeagueService.resolveLeague(leagueId);
        String key = resolvePeriodKey(periodType, periodKey);
        List<UserScore> scores = userScoreRepository.findByLeagueAndPeriodTypeAndPeriodKeyOrderByTotalPointsDescUserIdAsc(
                league, periodType, key, org.springframework.data.domain.PageRequest.of(0, TOP_LIMIT));

        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        int rank = 1;
        for (UserScore score : scores) {
            entries.add(LeaderboardEntryResponse.builder()
                    .rank(rank++)
                    .userId(score.getUser().getId())
                    .username(score.getUser().getUsername())
                    .totalPoints(score.getTotalPoints())
                    .build());
        }
        premiumBadgeService.mark(entries, LeaderboardEntryResponse::getUserId, LeaderboardEntryResponse::setPremium);
        return entries;
    }

    @Transactional
    public void recalculateRanks() {
        recalculateRanks(null, PeriodType.ALL_TIME, "");
    }

    @Transactional
    public void recalculateRanks(Long leagueId, PeriodType periodType, String periodKey) {
        League league = globalLeagueService.resolveLeague(leagueId);
        String key = resolvePeriodKey(periodType, periodKey);
        List<UserScore> scores = userScoreRepository
                .findByLeagueAndPeriodTypeAndPeriodKeyOrderByTotalPointsDescUserIdAsc(league, periodType, key);

        int rank = 1;
        for (UserScore score : scores) {
            score.setRank(rank++);
        }
        userScoreRepository.saveAll(scores);
    }

    @Transactional(readOnly = true)
    public LeaderboardMeResponse getMyRank(User user, Long leagueId, PeriodType periodType, String periodKey) {
        League league = globalLeagueService.resolveLeague(leagueId);
        String key = resolvePeriodKey(periodType, periodKey);

        return userScoreRepository
                .findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
                        user.getId(), league.getId(), periodType, key)
                .map(score -> LeaderboardMeResponse.builder()
                        .rank(userScoreRepository.liveRank(score))
                        .totalPoints(score.getTotalPoints())
                        .leagueId(league.getId())
                        .periodType(periodType)
                        .periodKey(key)
                        .build())
                .orElse(LeaderboardMeResponse.builder()
                        .rank(null)
                        .totalPoints(0)
                        .leagueId(league.getId())
                        .periodType(periodType)
                        .periodKey(key)
                        .build());
    }

    private String resolvePeriodKey(PeriodType periodType, String periodKey) {
        if (periodKey != null && !periodKey.isBlank()) {
            return periodKey;
        }
        return PeriodKeyUtil.resolveKey(periodType, Instant.now());
    }
}
