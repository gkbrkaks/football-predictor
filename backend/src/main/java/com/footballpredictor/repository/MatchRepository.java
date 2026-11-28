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

    /**
     * Matches nobody played on (no coupon selection, no prediction) that are either older than
     * {@code cutoff} or belong to another data provider than the active one.
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT m.id FROM Match m
            WHERE (m.kickoffAt < :cutoff OR m.dataProvider <> :provider)
            AND NOT EXISTS (SELECT 1 FROM CouponSelection s WHERE s.match = m)
            AND NOT EXISTS (SELECT 1 FROM Prediction p WHERE p.match = m)
            """)
    List<Long> findUnusedIdsForCleanup(@org.springframework.data.repository.query.Param("cutoff") Instant cutoff,
                                      @org.springframework.data.repository.query.Param("provider") String provider,
                                      org.springframework.data.domain.Pageable page);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("DELETE FROM Match m WHERE m.id IN :ids")
    int deleteByIdIn(@org.springframework.data.repository.query.Param("ids") java.util.Collection<Long> ids);

    /** Kicked-off matches still marked SCHEDULED become LIVE (one statement instead of loading them all). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            UPDATE Match m SET m.status = com.footballpredictor.enums.MatchStatus.LIVE
            WHERE m.status = com.footballpredictor.enums.MatchStatus.SCHEDULED AND m.kickoffAt < :now
            """)
    int markStartedAsLive(@org.springframework.data.repository.query.Param("now") Instant now);
    Optional<Match> findByDataProviderAndExternalId(String dataProvider, String externalId);
    List<Match> findByDataProviderAndStatusInAndKickoffAtBetweenOrderByKickoffAtAsc(
            String dataProvider, List<MatchStatus> statuses, Instant from, Instant to);
    List<Match> findByDataProviderAndStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(
            String dataProvider, List<MatchStatus> statuses, Instant before);
    List<Match> findByStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(List<MatchStatus> statuses, Instant kickoffAt);
    List<Match> findByStatusNotAndKickoffAtBefore(MatchStatus status, Instant kickoffAt);
    List<Match> findBySeasonIdAndMatchWeekAndStatus(Long seasonId, int matchWeek, MatchStatus status);
    long countBySeasonIdAndMatchWeek(Long seasonId, int matchWeek);
}
