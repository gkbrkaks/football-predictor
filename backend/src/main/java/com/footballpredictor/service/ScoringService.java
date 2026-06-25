package com.footballpredictor.service;

import com.footballpredictor.entity.*;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.PredictionRepository;
import com.footballpredictor.repository.UserScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ScoringService {

    private static final int CORRECT_PREDICTION_POINTS = 3;

    private final PredictionRepository predictionRepository;
    private final UserScoreRepository userScoreRepository;
    private final LeaderboardService leaderboardService;

    @Transactional
    public void scoreFinishedMatch(Match match) {
        if (match.getStatus() != MatchStatus.FINISHED || match.getResult() == null) {
            return;
        }

        List<Prediction> predictions = predictionRepository
                .findByMatchIdAndSubmittedTrueAndScoredFalse(match.getId());

        for (Prediction prediction : predictions) {
            prediction.setLocked(true);
            prediction.setScored(true);
            int points = prediction.getPick() == match.getResult() ? CORRECT_PREDICTION_POINTS : 0;
            prediction.setPoints(points);

            UserScore userScore = userScoreRepository.findByUserId(prediction.getUser().getId())
                    .orElseThrow();
            userScore.setTotalPoints(userScore.getTotalPoints() + points);
            userScoreRepository.save(userScore);
        }

        predictionRepository.saveAll(predictions);
        leaderboardService.recalculateRanks();
    }
}
