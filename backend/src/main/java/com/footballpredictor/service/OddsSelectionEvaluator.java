package com.footballpredictor.service;

import com.footballpredictor.entity.CouponSelection;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.enums.SettlementResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Settles a single coupon selection from the full-time (regular time) score.
 * Unknown markets/outcomes are VOID (stake returned) instead of silently lost.
 */
@Component
public class OddsSelectionEvaluator {

    private static final Pattern SCORE = Pattern.compile("^(\\d+)\\s*[-:]\\s*(\\d+)$");

    public SettlementResult settle(CouponSelection selection, Match match) {
        if (match.getStatus() != null && match.getStatus().isVoid()) {
            return SettlementResult.VOID;
        }
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
            return SettlementResult.VOID;
        }
        return settle(selection.getMarketName(), selection.getOutcome(), selection.getLineValue(),
                match.getHomeScore(), match.getAwayScore());
    }

    public SettlementResult settle(String marketName, String rawOutcome, String lineValue, int home, int away) {
        String outcome = rawOutcome == null ? "" : rawOutcome.trim().toLowerCase(Locale.ROOT);

        return switch (MarketType.classify(marketName)) {
            case MATCH_WINNER -> matchWinner(outcome, home, away);
            case DOUBLE_CHANCE -> doubleChance(outcome, home, away);
            case OVER_UNDER -> overUnder(outcome, parse(lineValue), home + away);
            case BOTH_TEAMS_SCORE -> btts(outcome, home, away);
            case CORRECT_SCORE -> correctScore(outcome, home, away);
            case ASIAN_HANDICAP -> asianHandicap(outcome, parse(lineValue), home, away);
            case UNSUPPORTED -> SettlementResult.VOID;
        };
    }

    private SettlementResult matchWinner(String outcome, int home, int away) {
        String actual = home > away ? "home" : home < away ? "away" : "draw";
        return switch (outcome) {
            case "home", "1", "draw", "x", "away", "2" -> normalize1x2(outcome).equals(actual)
                    ? SettlementResult.WON : SettlementResult.LOST;
            default -> SettlementResult.VOID;
        };
    }

    private String normalize1x2(String outcome) {
        return switch (outcome) {
            case "1" -> "home";
            case "x" -> "draw";
            case "2" -> "away";
            default -> outcome;
        };
    }

    private SettlementResult doubleChance(String outcome, int home, int away) {
        boolean homeWin = home > away;
        boolean draw = home == away;
        boolean awayWin = home < away;
        Boolean won = switch (outcome.replace(" ", "").replace("/", "")) {
            case "1x", "homedraw" -> homeWin || draw;
            case "12", "homeaway" -> homeWin || awayWin;
            case "x2", "drawaway" -> draw || awayWin;
            default -> null;
        };
        if (won == null) {
            return SettlementResult.VOID;
        }
        return won ? SettlementResult.WON : SettlementResult.LOST;
    }

    private SettlementResult overUnder(String outcome, BigDecimal line, int totalGoals) {
        if (line == null || !(outcome.equals("over") || outcome.equals("under"))) {
            return SettlementResult.VOID;
        }
        boolean over = outcome.equals("over");
        return splitLine(line.doubleValue(), l -> compare(over ? totalGoals - l : l - totalGoals));
    }

    private SettlementResult asianHandicap(String outcome, BigDecimal line, int home, int away) {
        if (line == null || !(outcome.equals("home") || outcome.equals("away"))) {
            return SettlementResult.VOID;
        }
        boolean homeSide = outcome.equals("home");
        return splitLine(line.doubleValue(), l -> {
            double diff = home + l - away;
            return compare(homeSide ? diff : -diff);
        });
    }

    private SettlementResult btts(String outcome, int home, int away) {
        boolean both = home > 0 && away > 0;
        return switch (outcome) {
            case "yes" -> both ? SettlementResult.WON : SettlementResult.LOST;
            case "no" -> both ? SettlementResult.LOST : SettlementResult.WON;
            default -> SettlementResult.VOID;
        };
    }

    private SettlementResult correctScore(String outcome, int home, int away) {
        Matcher m = SCORE.matcher(outcome);
        if (!m.matches()) {
            return SettlementResult.VOID;
        }
        return Integer.parseInt(m.group(1)) == home && Integer.parseInt(m.group(2)) == away
                ? SettlementResult.WON : SettlementResult.LOST;
    }

    /** Quarter lines (x.25 / x.75) are split into two half-stakes on the adjacent half/whole lines. */
    private SettlementResult splitLine(double line, DoubleFunction<SettlementResult> settleAt) {
        double quarters = line * 4;
        boolean isQuarter = Math.abs(quarters - Math.rint(quarters)) < 1e-9 && ((long) Math.rint(quarters)) % 2 != 0;
        if (!isQuarter) {
            return settleAt.apply(line);
        }
        return SettlementResult.combineHalves(settleAt.apply(line - 0.25), settleAt.apply(line + 0.25));
    }

    private SettlementResult compare(double margin) {
        if (Math.abs(margin) < 1e-9) {
            return SettlementResult.PUSH;
        }
        return margin > 0 ? SettlementResult.WON : SettlementResult.LOST;
    }

    private BigDecimal parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim().replace("+", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
