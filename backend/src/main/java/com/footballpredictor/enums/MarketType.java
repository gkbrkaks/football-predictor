package com.footballpredictor.enums;

import java.util.Locale;
import java.util.Map;

/**
 * Markets the game can settle reliably from the full-time (90 min) score.
 * Anything not listed here is {@link #UNSUPPORTED}: it is not offered to users,
 * and legacy selections on it are settled as VOID.
 */
public enum MarketType {
    MATCH_WINNER,
    DOUBLE_CHANCE,
    OVER_UNDER,
    BOTH_TEAMS_SCORE,
    CORRECT_SCORE,
    /** Line value is expressed from the home team's perspective (e.g. -0.5 = home gives half a goal). */
    ASIAN_HANDICAP,
    UNSUPPORTED;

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
            Map.entry("both teams score", BOTH_TEAMS_SCORE),
            Map.entry("exact score", CORRECT_SCORE),
            Map.entry("asian handicap", ASIAN_HANDICAP),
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
}
