package com.ninetyduel.service;

import com.ninetyduel.entity.CouponSelection;
import com.ninetyduel.entity.Match;
import com.ninetyduel.enums.MarketType;
import com.ninetyduel.enums.SettlementResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Settles a single coupon selection from the regular-time score (and the half-time score for
 * half-based markets). Unknown markets/outcomes, and half-based markets without a reported
 * half-time score, are VOID (stake returned) instead of silently lost.
 */
@Component
public class OddsSelectionEvaluator {

    private static final Pattern SCORE = Pattern.compile("^(\\d+)\\s*[-:]\\s*(\\d+)$");
    private static final Pattern EXACT = Pattern.compile("^(\\d+)$");
    private static final Pattern AT_LEAST = Pattern.compile("^(\\d+)\\+$");
    private static final Pattern RANGE = Pattern.compile("^(\\d+)\\.\\.(\\d+)$");
    private static final Pattern MARGIN = Pattern.compile("^(home|away):(\\d+)(\\+?)$");

    /** Full-time score plus the optional half-time score. */
    public record FinalScore(int home, int away, Integer htHome, Integer htAway) {
        boolean hasHalfTime() {
            return htHome != null && htAway != null && htHome <= home && htAway <= away;
        }

        /** {home, away} goals scored in the given period. */
        int[] period(MarketType.Period period) {
            return switch (period) {
                case FULL -> new int[]{home, away};
                case FIRST -> new int[]{htHome, htAway};
                case SECOND -> new int[]{home - htHome, away - htAway};
            };
        }
    }

    public SettlementResult settle(CouponSelection selection, Match match) {
        if (match.getStatus() != null && match.getStatus().isVoid()) {
            return SettlementResult.VOID;
        }
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
            return SettlementResult.VOID;
        }
        return settle(selection.getMarketName(), selection.getOutcome(), selection.getLineValue(),
                new FinalScore(match.getHomeScore(), match.getAwayScore(),
                        match.getHtHomeScore(), match.getHtAwayScore()));
    }

    /** Full-time score only: half-based markets are VOID. */
    public SettlementResult settle(String marketName, String rawOutcome, String lineValue, int home, int away) {
        return settle(marketName, rawOutcome, lineValue, new FinalScore(home, away, null, null));
    }

    public SettlementResult settle(String marketName, String rawOutcome, String lineValue, FinalScore score) {
        String outcome = rawOutcome == null ? "" : rawOutcome.trim().toLowerCase(Locale.ROOT);
        MarketType type = MarketType.classify(marketName);
        if (!type.isSupported() || (type.needsHalfTime() && !score.hasHalfTime())) {
            return SettlementResult.VOID;
        }
        int[] p = score.period(type.period());
        int home = p[0];
        int away = p[1];

        return switch (type.kind()) {
            case WINNER -> matchWinner(outcome, home, away);
            case DOUBLE_CHANCE -> doubleChance(outcome, home, away);
            case DRAW_NO_BET -> drawNoBet(outcome, home, away);
            case OVER_UNDER -> overUnder(outcome, parse(lineValue), goals(type, home, away));
            case BTTS -> yesNo(outcome, home > 0 && away > 0);
            case CORRECT_SCORE -> correctScore(outcome, home, away);
            case ASIAN_HANDICAP -> asianHandicap(outcome, parse(lineValue), home, away);
            case HANDICAP_RESULT -> handicapResult(outcome, parse(lineValue), home, away);
            case ODD_EVEN -> oddEven(outcome, goals(type, home, away));
            case GOAL_COUNT -> goalCount(outcome, goals(type, home, away));
            case CLEAN_SHEET -> yesNo(outcome, (type.team() == MarketType.Team.HOME ? away : home) == 0);
            case WIN_TO_NIL -> side(outcome, home > away && away == 0, away > home && home == 0);
            case RESULT_BTTS -> resultBtts(outcome, home, away);
            case RESULT_TOTAL -> resultTotal(outcome, parse(lineValue), home, away);
            case TOTAL_BTTS -> totalBtts(outcome, parse(lineValue), home, away);
            case WINNING_MARGIN -> winningMargin(outcome, home, away);
            case HT_FT -> htFt(outcome, score);
            case WIN_BOTH_HALVES -> halves(outcome, score, true);
            case WIN_EITHER_HALF -> halves(outcome, score, false);
            case SCORE_BOTH_HALVES -> scoreBothHalves(outcome, score);
            case HIGHEST_SCORING_HALF -> highestScoringHalf(outcome, type, score);
            case NONE -> SettlementResult.VOID;
        };
    }

    private static int goals(MarketType type, int home, int away) {
        return switch (type.team()) {
            case BOTH -> home + away;
            case HOME -> home;
            case AWAY -> away;
        };
    }

    private static String result(int home, int away) {
        return home > away ? "home" : home < away ? "away" : "draw";
    }

    private SettlementResult matchWinner(String outcome, int home, int away) {
        return switch (outcome) {
            case "home", "1", "draw", "x", "away", "2" -> won(normalize1x2(outcome).equals(result(home, away)));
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
        return won == null ? SettlementResult.VOID : won(won);
    }

    private SettlementResult drawNoBet(String outcome, int home, int away) {
        if (home == away && (outcome.equals("home") || outcome.equals("away"))) {
            return SettlementResult.PUSH;
        }
        return side(outcome, home > away, away > home);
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

    /** 3-way handicap on whole goals: the home line is added to the home score, a level result wins "draw". */
    private SettlementResult handicapResult(String outcome, BigDecimal line, int home, int away) {
        if (line == null || line.stripTrailingZeros().scale() > 0
                || !(outcome.equals("home") || outcome.equals("draw") || outcome.equals("away"))) {
            return SettlementResult.VOID;
        }
        int adjusted = home + line.intValue();
        return won(outcome.equals(result(adjusted, away)));
    }

    private SettlementResult oddEven(String outcome, int goals) {
        return switch (outcome) {
            case "odd" -> won(goals % 2 == 1);
            case "even" -> won(goals % 2 == 0);
            default -> SettlementResult.VOID;
        };
    }

    private SettlementResult goalCount(String outcome, int goals) {
        Matcher m;
        if ((m = EXACT.matcher(outcome)).matches()) {
            return won(goals == Integer.parseInt(m.group(1)));
        }
        if ((m = AT_LEAST.matcher(outcome)).matches()) {
            return won(goals >= Integer.parseInt(m.group(1)));
        }
        if ((m = RANGE.matcher(outcome)).matches()) {
            return won(goals >= Integer.parseInt(m.group(1)) && goals <= Integer.parseInt(m.group(2)));
        }
        return SettlementResult.VOID;
    }

    private SettlementResult resultBtts(String outcome, int home, int away) {
        String[] parts = outcome.split("/");
        if (parts.length != 2 || !isResult(parts[0]) || !(parts[1].equals("yes") || parts[1].equals("no"))) {
            return SettlementResult.VOID;
        }
        boolean btts = home > 0 && away > 0;
        return won(parts[0].equals(result(home, away)) && btts == parts[1].equals("yes"));
    }

    private SettlementResult resultTotal(String outcome, BigDecimal line, int home, int away) {
        String[] parts = outcome.split("/");
        if (parts.length != 2 || !isResult(parts[0]) || !isHalfLine(line)) {
            return SettlementResult.VOID;
        }
        Boolean over = overFlag(parts[1]);
        if (over == null) {
            return SettlementResult.VOID;
        }
        boolean goalsOk = (home + away > line.doubleValue()) == over;
        return won(parts[0].equals(result(home, away)) && goalsOk);
    }

    private SettlementResult totalBtts(String outcome, BigDecimal line, int home, int away) {
        String[] parts = outcome.split("/");
        if (parts.length != 2 || !isHalfLine(line) || !(parts[1].equals("yes") || parts[1].equals("no"))) {
            return SettlementResult.VOID;
        }
        Boolean over = overFlag(parts[0]);
        if (over == null) {
            return SettlementResult.VOID;
        }
        boolean goalsOk = (home + away > line.doubleValue()) == over;
        boolean btts = home > 0 && away > 0;
        return won(goalsOk && btts == parts[1].equals("yes"));
    }

    private SettlementResult winningMargin(String outcome, int home, int away) {
        if (outcome.equals("score_draw")) {
            return won(home == away && home > 0);
        }
        if (outcome.equals("no_score_draw")) {
            return won(home == 0 && away == 0);
        }
        Matcher m = MARGIN.matcher(outcome);
        if (!m.matches()) {
            return SettlementResult.VOID;
        }
        int margin = m.group(1).equals("home") ? home - away : away - home;
        int wanted = Integer.parseInt(m.group(2));
        return won(m.group(3).isEmpty() ? margin == wanted : margin >= wanted);
    }

    private SettlementResult htFt(String outcome, FinalScore score) {
        String[] parts = outcome.split("/");
        if (parts.length != 2 || !isResult(parts[0]) || !isResult(parts[1])) {
            return SettlementResult.VOID;
        }
        return won(parts[0].equals(result(score.htHome(), score.htAway()))
                && parts[1].equals(result(score.home(), score.away())));
    }

    /** both = win both halves, otherwise win at least one half. */
    private SettlementResult halves(String outcome, FinalScore score, boolean both) {
        if (!(outcome.equals("home") || outcome.equals("away"))) {
            return SettlementResult.VOID;
        }
        int[] first = score.period(MarketType.Period.FIRST);
        int[] second = score.period(MarketType.Period.SECOND);
        boolean first1 = outcome.equals(result(first[0], first[1]));
        boolean second1 = outcome.equals(result(second[0], second[1]));
        return won(both ? first1 && second1 : first1 || second1);
    }

    private SettlementResult scoreBothHalves(String outcome, FinalScore score) {
        int[] first = score.period(MarketType.Period.FIRST);
        int[] second = score.period(MarketType.Period.SECOND);
        return side(outcome, first[0] > 0 && second[0] > 0, first[1] > 0 && second[1] > 0);
    }

    private SettlementResult highestScoringHalf(String outcome, MarketType type, FinalScore score) {
        int[] first = score.period(MarketType.Period.FIRST);
        int[] second = score.period(MarketType.Period.SECOND);
        int g1 = goals(type, first[0], first[1]);
        int g2 = goals(type, second[0], second[1]);
        return switch (outcome) {
            case "first" -> won(g1 > g2);
            case "second" -> won(g2 > g1);
            case "equal" -> won(g1 == g2);
            default -> SettlementResult.VOID;
        };
    }

    private SettlementResult correctScore(String outcome, int home, int away) {
        Matcher m = SCORE.matcher(outcome);
        if (!m.matches()) {
            return SettlementResult.VOID;
        }
        return won(Integer.parseInt(m.group(1)) == home && Integer.parseInt(m.group(2)) == away);
    }

    private SettlementResult yesNo(String outcome, boolean happened) {
        return switch (outcome) {
            case "yes" -> won(happened);
            case "no" -> won(!happened);
            default -> SettlementResult.VOID;
        };
    }

    /** "home" / "away" outcome of a team market. */
    private SettlementResult side(String outcome, boolean homeHappened, boolean awayHappened) {
        return switch (outcome) {
            case "home" -> won(homeHappened);
            case "away" -> won(awayHappened);
            default -> SettlementResult.VOID;
        };
    }

    private static boolean isResult(String value) {
        return value.equals("home") || value.equals("draw") || value.equals("away");
    }

    private static Boolean overFlag(String value) {
        return switch (value) {
            case "over" -> true;
            case "under" -> false;
            default -> null;
        };
    }

    /** Combined markets are only offered on x.5 lines, which can never push. */
    private static boolean isHalfLine(BigDecimal line) {
        return line != null && line.remainder(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.5")) == 0;
    }

    private static SettlementResult won(boolean won) {
        return won ? SettlementResult.WON : SettlementResult.LOST;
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
