package com.footballpredictor.repository;

import com.footballpredictor.entity.Prediction;
import com.footballpredictor.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    List<Prediction> findByUserOrderByCreatedAtDesc(User user);
    Optional<Prediction> findByUserAndMatchId(User user, Long matchId);
    List<Prediction> findByUserAndMatchIdIn(User user, java.util.Collection<Long> matchIds);

    /** Locks submitted predictions of every match that has kicked off (one statement instead of a loop). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            UPDATE Prediction p SET p.locked = true
            WHERE p.submitted = true AND p.locked = false
            AND p.match.id IN (SELECT m.id FROM Match m WHERE m.kickoffAt < :now)
            """)
    int lockSubmittedForMatchesStartedBefore(@org.springframework.data.repository.query.Param("now") java.time.Instant now);
    List<Prediction> findByMatchIdAndLockedFalse(Long matchId);
    List<Prediction> findByMatchIdAndSubmittedTrueAndScoredFalse(Long matchId);
    List<Prediction> findByUserAndSubmittedTrueOrderByCreatedAtDesc(User user);

    long countByUserAndMatchSeasonIdAndMatchMatchWeekAndSubmittedTrue(
            User user, Long seasonId, int matchWeek);
}
