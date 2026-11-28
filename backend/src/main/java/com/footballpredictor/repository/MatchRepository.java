package com.footballpredictor.repository;

import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.Prediction;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    /** Updates only the odds summary columns, so a concurrent status/score update is never overwritten. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            UPDATE Match m SET m.mlOddsJson = :mlOddsJson, m.oddsFetchedAt = :fetchedAt, m.oddsJson = null
            WHERE m.id = :id
            """)
    int updateOddsSummary(@org.springframework.data.repository.query.Param("id") Long id,
                          @org.springframework.data.repository.query.Param("mlOddsJson") String mlOddsJson,
                          @org.springframework.data.repository.query.Param("fetchedAt") Instant fetchedAt);

    List<Match> findAllByOrderByKickoffAtAsc();
    List<Match> findByStatusOrderByKickoffAtAsc(MatchStatus status);
    List<Match> findByStatusIn(List<MatchStatus> statuses);
    List<Match> findByStatus(MatchStatus status);
    Optional<Match> findByExternalId(String externalId);
    List<Match> findByStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(List<MatchStatus> statuses, Instant kickoffAt);
    List<Match> findByStatusNotAndKickoffAtBefore(MatchStatus status, Instant kickoffAt);
    List<Match> findBySeasonIdAndMatchWeekAndStatus(Long seasonId, int matchWeek, MatchStatus status);
    long countBySeasonIdAndMatchWeek(Long seasonId, int matchWeek);
}
