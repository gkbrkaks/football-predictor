package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.PeriodType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserScoreRepository extends JpaRepository<UserScore, Long> {

    Optional<UserScore> findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
            Long userId, Long leagueId, PeriodType periodType, String periodKey);

    /** Ranking order: points, then the earlier member first (stable for ties). */
    List<UserScore> findByLeagueAndPeriodTypeAndPeriodKeyOrderByTotalPointsDescUserIdAsc(
            League league, PeriodType periodType, String periodKey, Pageable page);

    List<UserScore> findByLeagueAndPeriodTypeAndPeriodKeyOrderByTotalPointsDescUserIdAsc(
            League league, PeriodType periodType, String periodKey);

    @Query("""
            SELECT COUNT(s) FROM UserScore s
            WHERE s.league.id = :leagueId AND s.periodType = :periodType AND s.periodKey = :periodKey
              AND (s.totalPoints > :points OR (s.totalPoints = :points AND s.user.id < :userId))
            """)
    long countAhead(@Param("leagueId") Long leagueId, @Param("periodType") PeriodType periodType,
                    @Param("periodKey") String periodKey, @Param("points") int points, @Param("userId") Long userId);

    /** Current rank in the same order as the leaderboard (never stale, also for brand-new players). */
    default Integer liveRank(UserScore score) {
        return (int) countAhead(score.getLeague().getId(), score.getPeriodType(), score.getPeriodKey(),
                score.getTotalPoints(), score.getUser().getId()) + 1;
    }

    List<UserScore> findByLeagueAndPeriodTypeAndPeriodKeyOrderByTotalPointsDesc(
            League league, PeriodType periodType, String periodKey);

    default Optional<UserScore> findGlobalAllTimeByUserId(Long userId, Long leagueId) {
        return findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
                userId, leagueId, PeriodType.ALL_TIME, "");
    }

    /** @deprecated use findGlobalAllTimeByUserId */
    default Optional<UserScore> findByUserId(Long userId) {
        return findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
                userId, 1L, PeriodType.ALL_TIME, "");
    }

    List<UserScore> findByLeagueOrderByTotalPointsDesc(League league);
}
