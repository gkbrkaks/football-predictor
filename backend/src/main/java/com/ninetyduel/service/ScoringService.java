package com.ninetyduel.service;

import com.ninetyduel.entity.*;
import com.ninetyduel.enums.CouponStatus;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.enums.SettlementResult;
import com.ninetyduel.repository.CouponRepository;
import com.ninetyduel.repository.CouponSelectionRepository;
import com.ninetyduel.repository.CreditWalletRepository;
import com.ninetyduel.repository.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
        if (match.getStatus() != null && match.getStatus().isVoid()) {
            settleVoidMatch(match);
            return;
        }
        if (match.getStatus() != MatchStatus.FINISHED || match.getResult() == null) {
            return;
        }

        scoreLegacyPredictions(match);
        scoreCouponSelections(match);
    }

    /** Cancelled/abandoned match: every open selection is VOID (stake multiplier 1.0). */
    @Transactional
    public void settleVoidMatch(Match match) {
        List<Prediction> predictions = predictionRepository
                .findByMatchIdAndSubmittedTrueAndScoredFalse(match.getId());
        for (Prediction prediction : predictions) {
            prediction.setLocked(true);
            prediction.setScored(true);
            prediction.setPoints(0);
        }
        predictionRepository.saveAll(predictions);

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
                    "{\"matchId\":" + match.getId() + ",\"points\":" + points + "}");
        }
        predictionRepository.saveAll(predictions);
    }

    private void scoreCouponSelections(Match match) {
        List<CouponSelection> selections = couponSelectionRepository.findUnscoredByMatchId(match.getId());

        for (CouponSelection selection : selections) {
            Coupon coupon = selection.getCoupon();
            SettlementResult result = oddsSelectionEvaluator.settle(selection, match);

            boolean alreadyClosed = coupon.getStatus() == CouponStatus.SCORED;

            selection.setScored(true);
            selection.setSettlement(result);
            selection.setPoints(result.isWinning() ? 1 : 0);
            coupon.setScoredCount(coupon.getScoredCount() + 1);
            if (result.isWinning()) {
                gamificationService.onSelectionCorrect(coupon.getUser());
            }
            gamificationService.recordSelectionResult(coupon.getUser(), result);

            couponSelectionRepository.save(selection);

            if (alreadyClosed) {
                // Coupon was already lost on an earlier selection: record this result for display only.
                couponRepository.save(coupon);
                continue;
            }

            boolean couponComplete = coupon.getScoredCount() >= coupon.getSelectionsCount();
            // One losing selection decides the coupon: close it now instead of waiting for the other matches.
            boolean couponLost = result.multiplier(selection.getOdds()).signum() == 0
                    || couponSelectionRepository.existsByCouponIdAndSettlement(coupon.getId(), SettlementResult.LOST);
            if (couponComplete || couponLost) {
                finalizeCoupon(coupon, match.getUpdatedAt());
            } else {
                couponRepository.save(coupon);
                notificationService.notify(coupon.getUser(), NotificationType.MATCH_RESULT,
                        match.getHomeTeam() + " vs " + match.getAwayTeam(),
                        buildCouponSelectionText(match, result),
                        "{\"matchId\":" + match.getId() + ",\"couponId\":" + coupon.getId() + "}");
            }
        }
    }

    /** Combined multiplier of all selections; 0 if any selection lost. */
    static BigDecimal combinedMultiplier(List<CouponSelection> selections) {
        BigDecimal product = BigDecimal.ONE;
        for (CouponSelection selection : selections) {
            SettlementResult result = selection.getSettlement() != null
                    ? selection.getSettlement()
                    : (selection.getPoints() > 0 ? SettlementResult.WON : SettlementResult.LOST);
            product = product.multiply(result.multiplier(selection.getOdds()));
        }
        return product;
    }

    private void finalizeCoupon(Coupon coupon, java.time.Instant scoredAt) {
        List<CouponSelection> selections = couponSelectionRepository
                .findByCouponIdOrderByCreatedAtAsc(coupon.getId());

        BigDecimal multiplier = combinedMultiplier(selections);
        int payout = multiplier.multiply(BigDecimal.valueOf(coupon.getStakeAmount()))
                .setScale(0, RoundingMode.HALF_UP).intValue();
        boolean won = multiplier.compareTo(BigDecimal.ONE) > 0;
        boolean lost = multiplier.signum() == 0;

        coupon.setTotalPoints(won ? payout : 0);
        coupon.setStatus(CouponStatus.SCORED);
        coupon.setLocked(true);
        couponRepository.save(coupon);

        CreditWallet wallet = resolveWallet(coupon);
        User user = coupon.getUser();

        if (won) {
            periodScoreService.addPointsForLeague(
                    user, resolveTargetLeague(coupon), payout, scoredAt);
            creditWalletService.applyCouponWin(wallet, coupon.getStakeAmount(), payout, coupon.getId());

            boolean anyExact = selections.stream().anyMatch(this::isSelectionExactScore);
            gamificationService.onPredictionScored(user, payout, anyExact, true, selections.size());
            gamificationService.recordCouponResult(user, true, multiplier);

            notificationService.notify(user, NotificationType.MATCH_RESULT,
                    "Kupon kazandı!",
                    "Kupon tuttu. +" + payout + " sıralama puanı.",
                    "{\"couponId\":" + coupon.getId() + ",\"points\":" + payout + ",\"won\":true}");
        } else if (lost) {
            creditWalletService.applyCouponLoss(wallet, coupon.getId());
            gamificationService.onPredictionScored(user, 0, false, false, selections.size());
            gamificationService.recordCouponResult(user, false, null);

            long lostSelections = selections.stream()
                    .filter(s -> s.getSettlement() == SettlementResult.LOST).count();
            notificationService.notify(user, NotificationType.MATCH_RESULT,
                    "Kupon kaybedildi",
                    lostSelections + " seçim tutmadı. Sıralama puanı yok.",
                    "{\"couponId\":" + coupon.getId() + ",\"points\":0,\"won\":false}");
        } else {
            // all void/push, or partially returned (half-lost lines): give back what is owed, no ranking points
            creditWalletService.applyCouponRefund(wallet, payout, coupon.getId());
            notificationService.notify(user, NotificationType.MATCH_RESULT,
                    "Kupon iade edildi",
                    payout + " kredi iade edildi (iptal/iade olan seçimler).",
                    "{\"couponId\":" + coupon.getId() + ",\"points\":0,\"refund\":" + payout + "}");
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

    private String buildCouponSelectionText(Match match, SettlementResult result) {
        if (match.getStatus() != null && match.getStatus().isVoid()) {
            return "Maç iptal edildi. Seçim iade (oran 1.00) sayıldı.";
        }
        String score = match.getHomeScore() + "-" + match.getAwayScore();
        return switch (result) {
            case WON -> "Sonuç " + score + ". Seçim tuttu (kupon tamamlanınca puan hesaplanır).";
            case HALF_WON -> "Sonuç " + score + ". Seçimin yarısı kazandı, yarısı iade.";
            case HALF_LOST -> "Sonuç " + score + ". Seçimin yarısı kaybetti, yarısı iade.";
            case PUSH, VOID -> "Sonuç " + score + ". Seçim iade (oran 1.00) sayıldı.";
            case LOST -> "Sonuç " + score + ". Seçim tutmadı.";
        };
    }

    private String buildLegacyResultText(Match match, int selectionPoints) {
        String score = match.getHomeScore() + "-" + match.getAwayScore();
        if (selectionPoints > 0) {
            return "Sonuç " + score + ". Tahmin tuttu.";
        }
        return "Sonuç " + score + ". Tahmin tutmadı.";
    }
}
