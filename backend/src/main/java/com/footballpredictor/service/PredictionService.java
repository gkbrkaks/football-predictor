package com.footballpredictor.service;

import com.footballpredictor.dto.request.BatchPredictionRequest;
import com.footballpredictor.dto.request.PredictionRequest;
import com.footballpredictor.dto.response.BatchSubmitResponse;
import com.footballpredictor.dto.response.PredictionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.Prediction;
import com.footballpredictor.entity.User;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.repository.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PredictionService {

    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;
    private final DemoRoundService demoRoundService;
    private final GamificationService gamificationService;
    private final CreditService creditService;

    @Transactional(readOnly = true)
    public List<PredictionResponse> getMyPredictions(User user) {
        return predictionRepository.findByUserAndSubmittedTrueOrderByCreatedAtDesc(user).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public BatchSubmitResponse submitBatch(User user, BatchPredictionRequest request) {
        if (request.getPredictions() == null || request.getPredictions().isEmpty()) {
            throw new ApiException("En az bir tahmin seçmelisin", HttpStatus.BAD_REQUEST);
        }

        demoRoundService.assertCanSubmit();

        int stake = request.getStakeAmount();
        int remaining = creditService.deductStake(user, stake);

        List<PredictionResponse> saved = new ArrayList<>();
        for (PredictionRequest item : request.getPredictions()) {
            saved.add(savePrediction(user, item, stake));
        }

        demoRoundService.onCouponSubmitted();

        return BatchSubmitResponse.builder()
                .submittedCount(saved.size())
                .stakeAmount(stake)
                .remainingCredits(remaining)
                .predictions(saved)
                .build();
    }

    @Transactional
    public PredictionResponse createOrUpdate(User user, PredictionRequest request) {
        if (request.getStakeAmount() == null) {
            throw new ApiException("Kupon kredisi gerekli (min " + CreditService.MIN_STAKE + ")",
                    HttpStatus.BAD_REQUEST);
        }
        demoRoundService.assertCanSubmit();
        creditService.deductStake(user, request.getStakeAmount());
        PredictionResponse response = savePrediction(user, request, request.getStakeAmount());
        demoRoundService.onCouponSubmitted();
        return response;
    }

    @Transactional
    public void lockStartedMatches() {
        if (demoRoundService.isEnabled()) {
            return;
        }
        Instant now = Instant.now();
        List<Match> started = matchRepository.findByStatusNotAndKickoffAtBefore(
                com.footballpredictor.enums.MatchStatus.FINISHED, now);

        for (Match match : started) {
            if (match.getStatus() == com.footballpredictor.enums.MatchStatus.SCHEDULED) {
                match.setStatus(com.footballpredictor.enums.MatchStatus.LIVE);
                matchRepository.save(match);
            }
            predictionRepository.findByMatchIdAndLockedFalse(match.getId()).forEach(p -> {
                if (p.isSubmitted()) {
                    p.setLocked(true);
                    predictionRepository.save(p);
                }
            });
        }
    }

    private PredictionResponse savePrediction(User user, PredictionRequest request, int stakeAmount) {
        Match match = matchRepository.findById(request.getMatchId())
                .orElseThrow(() -> new ApiException("Maç bulunamadı: " + request.getMatchId(), HttpStatus.NOT_FOUND));

        if (!demoRoundService.isEnabled() && match.hasStarted()) {
            throw new ApiException("Maç başlamış: " + match.getHomeTeam(), HttpStatus.CONFLICT);
        }

        if (match.getStatus() == com.footballpredictor.enums.MatchStatus.FINISHED) {
            throw new ApiException("Maç bitmiş: " + match.getHomeTeam(), HttpStatus.CONFLICT);
        }

        Prediction prediction = predictionRepository.findByUserAndMatchId(user, match.getId())
                .orElseGet(() -> Prediction.builder()
                        .user(user)
                        .match(match)
                        .build());

        if (prediction.isLocked() || (prediction.isSubmitted() && match.hasStarted()
                && !demoRoundService.isEnabled())) {
            throw new ApiException("Tahmin kilitli, değiştirilemez", HttpStatus.CONFLICT);
        }

        boolean isNew = prediction.getId() == null;

        prediction.setPick(request.getPick());
        prediction.setPredictedHomeScore(request.getPredictedHomeScore());
        prediction.setPredictedAwayScore(request.getPredictedAwayScore());
        prediction.setStakeAmount(stakeAmount);
        prediction.setSubmitted(true);
        prediction.setLocked(false);
        prediction.setScored(false);
        prediction.setPoints(0);

        Prediction saved = predictionRepository.save(prediction);
        if (isNew) {
            gamificationService.onPredictionSubmitted(user);
        }

        return toResponse(saved);
    }

    private PredictionResponse toResponse(Prediction prediction) {
        Match match = prediction.getMatch();
        boolean locked = prediction.isLocked()
                || (demoRoundService.isEnabled() && !demoRoundService.isBettingOpen() && prediction.isSubmitted())
                || (!demoRoundService.isEnabled() && match.hasStarted());

        return PredictionResponse.builder()
                .id(prediction.getId())
                .matchId(match.getId())
                .homeTeam(match.getHomeTeam())
                .awayTeam(match.getAwayTeam())
                .pick(prediction.getPick())
                .predictedHomeScore(prediction.getPredictedHomeScore())
                .predictedAwayScore(prediction.getPredictedAwayScore())
                .matchHomeScore(match.getHomeScore())
                .matchAwayScore(match.getAwayScore())
                .matchResult(match.getResult())
                .points(prediction.getPoints())
                .submitted(prediction.isSubmitted())
                .scored(prediction.isScored())
                .locked(locked)
                .stakeAmount(prediction.getStakeAmount())
                .createdAt(prediction.getCreatedAt())
                .build();
    }
}
