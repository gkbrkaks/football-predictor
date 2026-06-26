package com.footballpredictor.service;

import com.footballpredictor.entity.*;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ScoringService {

    public static final int CORRECT_RESULT_POINTS = 3;
    public static final int EXACT_SCORE_POINTS = 5;

    private final PredictionRepository predictionRepository;
    private final PeriodScoreService periodScoreService;
    private final WeeklyBonusService weeklyBonusService;
    private final GamificationService gamificationService;
    private final NotificationService notificationService;

    @Transactional
    public void scoreFinishedMatch(Match match) {
        if (match.getStatus() != MatchStatus.FINISHED || match.getResult() == null) {
            return;
        }

        List<Prediction> predictions = predictionRepository
                .findByMatchIdAndSubmittedTrueAndScoredFalse(match.getId());

        for (Prediction prediction : predictions) {
            scorePrediction(prediction, match);
        }

        predictionRepository.saveAll(predictions);
    }

    private void scorePrediction(Prediction prediction, Match match) {
        prediction.setLocked(true);
        prediction.setScored(true);

        int points = calculatePoints(prediction, match);
        boolean exactScore = isExactScore(prediction, match);
        boolean correct = points > 0;

        prediction.setPoints(points);

        if (points > 0) {
            periodScoreService.addPoints(prediction.getUser(), points, match.getUpdatedAt());
        }

        gamificationService.onPredictionScored(prediction.getUser(), points, exactScore, correct);

        User user = prediction.getUser();
        weeklyBonusService.checkAndAward(user, match);
        periodScoreService.recalculateRanksForUserLeagues(user);

        String resultText = buildResultText(match, points);
        notificationService.notify(user, NotificationType.MATCH_RESULT,
                match.getHomeTeam() + " vs " + match.getAwayTeam(),
                resultText,
                "{\"matchId\":" + match.getId() + ",\"points\":" + points + "}");
    }

    private int calculatePoints(Prediction prediction, Match match) {
        if (isExactScore(prediction, match)) {
            return EXACT_SCORE_POINTS;
        }
        if (prediction.getPick() == match.getResult()) {
            return CORRECT_RESULT_POINTS;
        }
        return 0;
    }

    private boolean isExactScore(Prediction prediction, Match match) {
        if (prediction.getPredictedHomeScore() == null || prediction.getPredictedAwayScore() == null) {
            return false;
        }
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
            return false;
        }
        return prediction.getPredictedHomeScore().equals(match.getHomeScore())
                && prediction.getPredictedAwayScore().equals(match.getAwayScore());
    }

    private String buildResultText(Match match, int points) {
        String score = match.getHomeScore() + "-" + match.getAwayScore();
        if (points == EXACT_SCORE_POINTS) {
            return "Tam skor! Sonuç " + score + ". +" + points + " puan.";
        }
        if (points == CORRECT_RESULT_POINTS) {
            return "Doğru tahmin! Sonuç " + score + ". +" + points + " puan.";
        }
        return "Sonuç " + score + ". Bu sefer puan yok.";
    }
}
