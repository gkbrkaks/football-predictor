package com.ninetyduel.enums;

import java.util.Locale;
import java.util.Map;

/**
 * Markets the game can settle reliably from the regular-time and half-time scores.
 * Anything not listed here is {@link #UNSUPPORTED}: it is not offered to users,
 * and legacy selections on it are settled as VOID.
 * <p>
 * A market is described by its {@link Kind} (how it is settled), the {@link Period} whose goals
 * count and, for team markets, the {@link Team} whose goals count.
 */
public enum MarketType {
    MATCH_WINNER(Kind.WINNER),
    DOUBLE_CHANCE(Kind.DOUBLE_CHANCE),
    OVER_UNDER(Kind.OVER_UNDER),
    BOTH_TEAMS_SCORE(Kind.BTTS),
    CORRECT_SCORE(Kind.CORRECT_SCORE),
    /** Line value is expressed from the home team's perspective (e.g. -0.5 = home gives half a goal). */
    ASIAN_HANDICAP(Kind.ASIAN_HANDICAP),

    DRAW_NO_BET(Kind.DRAW_NO_BET),
    /** European (3-way) handicap; the line is the home team's for all three outcomes. */
    HANDICAP_RESULT(Kind.HANDICAP_RESULT),
    HOME_OVER_UNDER(Kind.OVER_UNDER, Period.FULL, Team.HOME),
    AWAY_OVER_UNDER(Kind.OVER_UNDER, Period.FULL, Team.AWAY),
    ODD_EVEN(Kind.ODD_EVEN),
    HOME_ODD_EVEN(Kind.ODD_EVEN, Period.FULL, Team.HOME),
    AWAY_ODD_EVEN(Kind.ODD_EVEN, Period.FULL, Team.AWAY),
    /** Outcomes: "2" (exactly), "7+" (at least), "2..3" (inclusive range). */
    TOTAL_GOALS(Kind.GOAL_COUNT),
    HOME_TOTAL_GOALS(Kind.GOAL_COUNT, Period.FULL, Team.HOME),
    AWAY_TOTAL_GOALS(Kind.GOAL_COUNT, Period.FULL, Team.AWAY),
    /** Team keeps a clean sheet: HOME = the home team concedes no goal. */
    CLEAN_SHEET_HOME(Kind.CLEAN_SHEET, Period.FULL, Team.HOME),
    CLEAN_SHEET_AWAY(Kind.CLEAN_SHEET, Period.FULL, Team.AWAY),
    WIN_TO_NIL(Kind.WIN_TO_NIL),
    /** Outcomes "home/yes", "draw/no", ... */
    RESULT_BTTS(Kind.RESULT_BTTS),
    /** Outcomes "home/over", "away/under", ... with the goal line in the line value. */
    RESULT_TOTAL(Kind.RESULT_TOTAL),
    /** Outcomes "over/yes", "under/no", ... with the goal line in the line value. */
    TOTAL_BTTS(Kind.TOTAL_BTTS),
    /** Outcomes "home:1", "away:4+", "score_draw", "no_score_draw". */
    WINNING_MARGIN(Kind.WINNING_MARGIN),

    FIRST_HALF_WINNER(Kind.WINNER, Period.FIRST),
    SECOND_HALF_WINNER(Kind.WINNER, Period.SECOND),
    FIRST_HALF_DOUBLE_CHANCE(Kind.DOUBLE_CHANCE, Period.FIRST),
    FIRST_HALF_OVER_UNDER(Kind.OVER_UNDER, Period.FIRST),
    SECOND_HALF_OVER_UNDER(Kind.OVER_UNDER, Period.SECOND),
    FIRST_HALF_BTTS(Kind.BTTS, Period.FIRST),
    SECOND_HALF_BTTS(Kind.BTTS, Period.SECOND),
    FIRST_HALF_CORRECT_SCORE(Kind.CORRECT_SCORE, Period.FIRST),
    FIRST_HALF_ASIAN_HANDICAP(Kind.ASIAN_HANDICAP, Period.FIRST),
    FIRST_HALF_HANDICAP_RESULT(Kind.HANDICAP_RESULT, Period.FIRST),
    FIRST_HALF_ODD_EVEN(Kind.ODD_EVEN, Period.FIRST),
    SECOND_HALF_ODD_EVEN(Kind.ODD_EVEN, Period.SECOND),
    FIRST_HALF_TOTAL_GOALS(Kind.GOAL_COUNT, Period.FIRST),
    SECOND_HALF_TOTAL_GOALS(Kind.GOAL_COUNT, Period.SECOND),
    FIRST_HALF_RESULT_TOTAL(Kind.RESULT_TOTAL, Period.FIRST),
    /** Outcomes "home/draw" = home leads at half time, match ends level. */
    HT_FT(Kind.HT_FT),
    WIN_BOTH_HALVES(Kind.WIN_BOTH_HALVES),
    WIN_EITHER_HALF(Kind.WIN_EITHER_HALF),
    SCORE_BOTH_HALVES(Kind.SCORE_BOTH_HALVES),
    /** Outcomes "first", "second", "equal". */
    HIGHEST_SCORING_HALF(Kind.HIGHEST_SCORING_HALF),
    HOME_HIGHEST_SCORING_HALF(Kind.HIGHEST_SCORING_HALF, Period.FULL, Team.HOME),
    AWAY_HIGHEST_SCORING_HALF(Kind.HIGHEST_SCORING_HALF, Period.FULL, Team.AWAY),

    UNSUPPORTED(Kind.NONE);

    public enum Kind {
        WINNER, DOUBLE_CHANCE, DRAW_NO_BET, OVER_UNDER, BTTS, CORRECT_SCORE, ASIAN_HANDICAP, HANDICAP_RESULT,
        ODD_EVEN, GOAL_COUNT, CLEAN_SHEET, WIN_TO_NIL, RESULT_BTTS, RESULT_TOTAL, TOTAL_BTTS, WINNING_MARGIN,
        HT_FT, WIN_BOTH_HALVES, WIN_EITHER_HALF, SCORE_BOTH_HALVES, HIGHEST_SCORING_HALF, NONE
    }

    /** Which goals count: the whole match, the first half or the second half only. */
    public enum Period { FULL, FIRST, SECOND }

    /** Whose goals count; BOTH for match markets. */
    public enum Team { BOTH, HOME, AWAY }

    private final Kind kind;
    private final Period period;
    private final Team team;

    MarketType(Kind kind) {
        this(kind, Period.FULL, Team.BOTH);
    }

    MarketType(Kind kind, Period period) {
        this(kind, period, Team.BOTH);
    }

    MarketType(Kind kind, Period period, Team team) {
        this.kind = kind;
        this.period = period;
        this.team = team;
    }

    private static final Map<String, MarketType> NAMES = Map.ofEntries(
            // Odds-API.io
            Map.entry("ml", MATCH_WINNER),
            Map.entry("spread", ASIAN_HANDICAP),
            Map.entry("totals", OVER_UNDER),
            Map.entry("both teams to score", BOTH_TEAMS_SCORE),
            Map.entry("correct score", CORRECT_SCORE),
            // API-Football (bet names)
            Map.entry("match winner", MATCH_WINNER),
            Map.entry("double chance", DOUBLE_CHANCE),
            Map.entry("goals over/under", OVER_UNDER),
            Map.entry("goal line", OVER_UNDER),
            Map.entry("both teams score", BOTH_TEAMS_SCORE),
            Map.entry("exact score", CORRECT_SCORE),
            Map.entry("asian handicap", ASIAN_HANDICAP),
            Map.entry("home/away", DRAW_NO_BET),
            Map.entry("handicap result", HANDICAP_RESULT),
            Map.entry("total - home", HOME_OVER_UNDER),
            Map.entry("total - away", AWAY_OVER_UNDER),
            Map.entry("odd/even", ODD_EVEN),
            Map.entry("home odd/even", HOME_ODD_EVEN),
            Map.entry("away odd/even", AWAY_ODD_EVEN),
            Map.entry("exact goals number", TOTAL_GOALS),
            Map.entry("number of goals in match", TOTAL_GOALS),
            Map.entry("home team exact goals number", HOME_TOTAL_GOALS),
            Map.entry("away team exact goals number", AWAY_TOTAL_GOALS),
            Map.entry("clean sheet - home", CLEAN_SHEET_HOME),
            Map.entry("clean sheet - away", CLEAN_SHEET_AWAY),
            Map.entry("win to nil", WIN_TO_NIL),
            Map.entry("results/both teams score", RESULT_BTTS),
            Map.entry("result/total goals", RESULT_TOTAL),
            Map.entry("total goals/both teams to score", TOTAL_BTTS),
            Map.entry("winning margin", WINNING_MARGIN),
            Map.entry("first half winner", FIRST_HALF_WINNER),
            Map.entry("second half winner", SECOND_HALF_WINNER),
            Map.entry("double chance - first half", FIRST_HALF_DOUBLE_CHANCE),
            Map.entry("goals over/under first half", FIRST_HALF_OVER_UNDER),
            Map.entry("goal line (1st half)", FIRST_HALF_OVER_UNDER),
            Map.entry("goals over/under - second half", SECOND_HALF_OVER_UNDER),
            Map.entry("both teams score - first half", FIRST_HALF_BTTS),
            Map.entry("both teams to score - second half", SECOND_HALF_BTTS),
            Map.entry("correct score - first half", FIRST_HALF_CORRECT_SCORE),
            Map.entry("asian handicap first half", FIRST_HALF_ASIAN_HANDICAP),
            Map.entry("handicap result - first half", FIRST_HALF_HANDICAP_RESULT),
            Map.entry("odd/even - first half", FIRST_HALF_ODD_EVEN),
            Map.entry("odd/even - second half", SECOND_HALF_ODD_EVEN),
            Map.entry("exact goals number - first half", FIRST_HALF_TOTAL_GOALS),
            Map.entry("second half exact goals number", SECOND_HALF_TOTAL_GOALS),
            Map.entry("rtg_h1", FIRST_HALF_RESULT_TOTAL),
            Map.entry("ht/ft double", HT_FT),
            Map.entry("win both halves", WIN_BOTH_HALVES),
            Map.entry("to win either half", WIN_EITHER_HALF),
            Map.entry("to score in both halves by teams", SCORE_BOTH_HALVES),
            Map.entry("highest scoring half", HIGHEST_SCORING_HALF),
            Map.entry("home highest scoring half", HOME_HIGHEST_SCORING_HALF),
            Map.entry("away highest scoring half", AWAY_HIGHEST_SCORING_HALF),
            // generic aliases
            Map.entry("1x2", MATCH_WINNER),
            Map.entry("match result", MATCH_WINNER),
            Map.entry("full time result", MATCH_WINNER),
            Map.entry("over/under", OVER_UNDER),
            Map.entry("total goals", OVER_UNDER),
            Map.entry("btts", BOTH_TEAMS_SCORE)
    );

    /** Exact (case-insensitive) match on known names; e.g. "Totals HT" or "Corners Totals" are UNSUPPORTED. */
    public static MarketType classify(String marketName) {
        if (marketName == null) {
            return UNSUPPORTED;
        }
        return NAMES.getOrDefault(marketName.trim().toLowerCase(Locale.ROOT), UNSUPPORTED);
    }

    public boolean isSupported() {
        return this != UNSUPPORTED;
    }

    public Kind kind() {
        return kind;
    }

    public Period period() {
        return period;
    }

    public Team team() {
        return team;
    }

    /** Settling needs the half-time score (void when the provider did not report it). */
    public boolean needsHalfTime() {
        return period != Period.FULL
                || kind == Kind.HT_FT
                || kind == Kind.WIN_BOTH_HALVES
                || kind == Kind.WIN_EITHER_HALF
                || kind == Kind.SCORE_BOTH_HALVES
                || kind == Kind.HIGHEST_SCORING_HALF;
    }
}
