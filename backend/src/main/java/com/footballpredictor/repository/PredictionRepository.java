package com.footballpredictor.repository;

import com.footballpredictor.entity.Prediction;
import com.footballpredictor.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    List<Prediction> findByUserOrderByCreatedAtDesc(User user);
    Optional<Prediction> findByUserAndMatchId(User user, Long matchId);
    List<Prediction> findByMatchIdAndLockedFalse(Long matchId);
    List<Prediction> findByMatchIdAndSubmittedTrueAndScoredFalse(Long matchId);
    List<Prediction> findByUserAndSubmittedTrueOrderByCreatedAtDesc(User user);

    long countByUserAndMatchSeasonIdAndMatchMatchWeekAndSubmittedTrue(
            User user, Long seasonId, int matchWeek);
}
