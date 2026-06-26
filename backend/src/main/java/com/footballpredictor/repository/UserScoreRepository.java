package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.PeriodType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserScoreRepository extends JpaRepository<UserScore, Long> {

    Optional<UserScore> findByUserIdAndLeagueIdAndPeriodTypeAndPeriodKey(
            Long userId, Long leagueId, PeriodType periodType, String periodKey);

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
