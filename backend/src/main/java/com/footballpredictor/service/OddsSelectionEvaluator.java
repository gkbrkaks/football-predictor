package com.footballpredictor.service;

import com.footballpredictor.entity.CouponSelection;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.PredictionPick;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class OddsSelectionEvaluator {

    public boolean isWon(CouponSelection selection, Match match) {
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
            return false;
        }

        String market = selection.getMarketName() != null
                ? selection.getMarketName().toLowerCase()
                : "";
        String outcome = selection.getOutcome() != null
                ? selection.getOutcome().toLowerCase()
                : "";

        if (market.contains("correct score")) {
            return evaluateCorrectScore(outcome, match);
        }
        if (isMlMarket(market)) {
            return evaluateMl(outcome, match);
        }
        if (market.contains("handicap") || market.contains("spread")) {
            return evaluateHandicap(outcome, selection.getLineValue(), match);
        }
        if (market.contains("over") || market.contains("under") || market.contains("total")) {
            return evaluateTotals(outcome, selection.getLineValue(), match);
        }
        if (market.contains("both teams") || market.contains("btts")) {
            return evaluateBtts(outcome, match);
        }

        if (selection.getPick() != null) {
            return selection.getPick() == match.getResult();
        }

        return false;
    }

    private boolean evaluateMl(String outcome, Match match) {
        PredictionPick result = match.getResult();
        if (result == null) {
            return false;
        }
        return switch (outcome) {
            case "home" -> result == PredictionPick.H;
            case "draw" -> result == PredictionPick.D;
            case "away" -> result == PredictionPick.A;
            default -> false;
        };
    }

    private boolean evaluateHandicap(String outcome, String lineValue, Match match) {
        BigDecimal hdp = parseDecimal(lineValue);
        if (hdp == null) {
            return false;
        }

        double adjustedHome = match.getHomeScore() + hdp.doubleValue();
        double away = match.getAwayScore();

        return switch (outcome) {
            case "home" -> adjustedHome > away;
            case "away" -> away > adjustedHome;
            default -> false;
        };
    }

    private boolean evaluateTotals(String outcome, String lineValue, Match match) {
        BigDecimal line = parseDecimal(lineValue);
        if (line == null) {
            return false;
        }

        double total = match.getHomeScore() + match.getAwayScore();
        return switch (outcome) {
            case "over" -> total > line.doubleValue();
            case "under" -> total < line.doubleValue();
            default -> false;
        };
    }

    private boolean evaluateBtts(String outcome, Match match) {
        boolean bothScored = match.getHomeScore() > 0 && match.getAwayScore() > 0;
        return switch (outcome) {
            case "yes" -> bothScored;
            case "no" -> !bothScored;
            default -> false;
        };
    }

    private boolean evaluateCorrectScore(String outcome, Match match) {
        String[] parts = outcome.split("-");
        if (parts.length != 2) {
            return false;
        }
        try {
            int home = Integer.parseInt(parts[0]);
            int away = Integer.parseInt(parts[1]);
            return home == match.getHomeScore() && away == match.getAwayScore();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isMlMarket(String market) {
        return market.equals("ml")
                || market.contains("match result")
                || market.contains("1x2");
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
