package com.footballpredictor.service;

import com.footballpredictor.entity.*;
import com.footballpredictor.enums.CouponStatus;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.CouponRepository;
import com.footballpredictor.repository.CouponSelectionRepository;
import com.footballpredictor.repository.CreditWalletRepository;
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
    private final CouponSelectionRepository couponSelectionRepository;
    private final CouponRepository couponRepository;
    private final CreditWalletRepository creditWalletRepository;
    private final CreditWalletService creditWalletService;
    private final PeriodScoreService periodScoreService;
    private final GlobalLeagueService globalLeagueService;
    private final GamificationService gamificationService;
    private final NotificationService notificationService;
    private final OddsSelectionEvaluator oddsSelectionEvaluator;

    @Transactional
    public void scoreFinishedMatch(Match match) {
        if (match.getStatus() != MatchStatus.FINISHED || match.getResult() == null) {
            return;
        }

        scoreLegacyPredictions(match);
        scoreCouponSelections(match);
    }

    private void scoreLegacyPredictions(Match match) {
        List<Prediction> predictions = predictionRepository
                .findByMatchIdAndSubmittedTrueAndScoredFalse(match.getId());

        for (Prediction prediction : predictions) {
            prediction.setLocked(true);
            prediction.setScored(true);
            int points = calculateLegacyPoints(prediction, match);
            prediction.setPoints(points);
            notificationService.notify(prediction.getUser(), NotificationType.MATCH_RESULT,
                    match.getHomeTeam() + " vs " + match.getAwayTeam(),
                    buildLegacyResultText(match, points),
                    "{\"matchId\":" + match.getId() + ",\"points\":0}");
        }
        predictionRepository.saveAll(predictions);
    }

    private void scoreCouponSelections(Match match) {
        List<CouponSelection> selections = couponSelectionRepository.findUnscoredByMatchId(match.getId());

        for (CouponSelection selection : selections) {
            Coupon coupon = selection.getCoupon();
            selection.setScored(true);

            boolean won = oddsSelectionEvaluator.isWon(selection, match);
            selection.setPoints(won ? 1 : 0);
            coupon.setScoredCount(coupon.getScoredCount() + 1);

            couponSelectionRepository.save(selection);

            boolean couponComplete = coupon.getScoredCount() >= coupon.getSelectionsCount();
            if (couponComplete) {
                finalizeCoupon(coupon, match.getUpdatedAt());
            } else {
                couponRepository.save(coupon);
                notificationService.notify(coupon.getUser(), NotificationType.MATCH_RESULT,
                        match.getHomeTeam() + " vs " + match.getAwayTeam(),
                        buildCouponSelectionText(match, won),
                        "{\"matchId\":" + match.getId() + ",\"couponId\":" + coupon.getId() + "}");
            }
        }
    }

    private void finalizeCoupon(Coupon coupon, java.time.Instant scoredAt) {
        List<CouponSelection> selections = couponSelectionRepository
                .findByCouponIdOrderByCreatedAtAsc(coupon.getId());

        boolean allWon = selections.stream().allMatch(s -> s.getPoints() > 0);
        int totalPoints = 0;
        if (allWon) {
            double oddsProduct = 1.0;
            for (CouponSelection selection : selections) {
                if (selection.getOdds() != null) {
                    oddsProduct *= selection.getOdds().doubleValue();
                }
            }
            totalPoints = (int) Math.round(coupon.getStakeAmount() * oddsProduct);
        }

        coupon.setTotalPoints(totalPoints);
        coupon.setStatus(CouponStatus.SCORED);
        coupon.setLocked(true);
        couponRepository.save(coupon);

        CreditWallet wallet = resolveWallet(coupon);
        User user = coupon.getUser();

        if (allWon) {
            periodScoreService.addPointsForLeague(
                    user, resolveTargetLeague(coupon), totalPoints, scoredAt);
            creditWalletService.applyCouponWin(wallet, coupon.getStakeAmount(), totalPoints, coupon.getId());

            boolean anyExact = selections.stream().anyMatch(this::isSelectionExactScore);
            gamificationService.onPredictionScored(user, totalPoints, anyExact, true);

            notificationService.notify(user, NotificationType.MATCH_RESULT,
                    "Kupon kazandı!",
                    "Tüm seçimler tuttu. +" + totalPoints + " sıralama puanı.",
                    "{\"couponId\":" + coupon.getId() + ",\"points\":" + totalPoints + ",\"won\":true}");
        } else {
            creditWalletService.applyCouponLoss(wallet, coupon.getId());
            gamificationService.onPredictionScored(user, 0, false, false);

            long lostSelections = selections.stream().filter(s -> s.getPoints() == 0).count();
            notificationService.notify(user, NotificationType.MATCH_RESULT,
                    "Kupon kaybedildi",
                    lostSelections + " seçim tutmadı. Sıralama puanı yok.",
                    "{\"couponId\":" + coupon.getId() + ",\"points\":0,\"won\":false}");
        }
    }

    private League resolveTargetLeague(Coupon coupon) {
        if (coupon.getLeague() != null) {
            return coupon.getLeague();
        }
        return globalLeagueService.getGlobalLeague();
    }

    private CreditWallet resolveWallet(Coupon coupon) {
        User user = coupon.getUser();
        if (coupon.getLeague() == null) {
            return creditWalletService.ensureGlobalWallet(user);
        }
        return creditWalletRepository.findByUserAndLeague(user, coupon.getLeague())
                .orElseGet(() -> creditWalletService.ensureLeagueWallet(user, coupon.getLeague()));
    }

    private int calculateLegacyPoints(Prediction prediction, Match match) {
        int base;
        if (isExactScore(prediction, match)) {
            base = EXACT_SCORE_POINTS;
        } else if (prediction.getPick() == match.getResult()) {
            base = CORRECT_RESULT_POINTS;
        } else {
            return 0;
        }
        int stake = prediction.getStakeAmount() != null
                ? prediction.getStakeAmount()
                : CreditWalletService.MIN_STAKE;
        return CreditWalletService.applyStakeMultiplier(base, stake);
    }

    private boolean isSelectionExactScore(CouponSelection selection) {
        if (selection.getPredictedHomeScore() == null || selection.getPredictedAwayScore() == null) {
            return false;
        }
        Match match = selection.getMatch();
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
            return false;
        }
        return selection.getPredictedHomeScore().equals(match.getHomeScore())
                && selection.getPredictedAwayScore().equals(match.getAwayScore());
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

    private String buildCouponSelectionText(Match match, boolean won) {
        String score = match.getHomeScore() + "-" + match.getAwayScore();
        if (won) {
            return "Sonuç " + score + ". Seçim tuttu (kupon tamamlanınca puan hesaplanır).";
        }
        return "Sonuç " + score + ". Seçim tutmadı.";
    }

    private String buildLegacyResultText(Match match, int selectionPoints) {
        String score = match.getHomeScore() + "-" + match.getAwayScore();
        if (selectionPoints > 0) {
            return "Sonuç " + score + ". Tahmin tuttu.";
        }
        return "Sonuç " + score + ". Tahmin tutmadı.";
    }
}
