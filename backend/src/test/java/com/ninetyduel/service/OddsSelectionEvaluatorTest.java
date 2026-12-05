package com.ninetyduel.service;

import com.ninetyduel.entity.CouponSelection;
import com.ninetyduel.entity.Match;
import com.ninetyduel.enums.MarketType;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.SettlementResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class OddsSelectionEvaluatorTest {

    private final OddsSelectionEvaluator evaluator = new OddsSelectionEvaluator();

    @ParameterizedTest(name = "{0} {1} {2} @ {3}-{4} => {5}")
    @CsvSource(nullValues = "null", value = {
            // 1X2
            "ML, home, null, 2, 1, WON",
            "ML, home, null, 1, 1, LOST",
            "ML, draw, null, 1, 1, WON",
            "Match Winner, away, null, 0, 2, WON",
            "1x2, 2, null, 0, 2, WON",
            // double chance
            "Double Chance, 1X, null, 1, 1, WON",
            "Double Chance, 12, null, 1, 1, LOST",
            "Double Chance, X2, null, 2, 0, LOST",
            // over / under (incl. push and asian quarter lines)
            "Totals, over, 2.5, 2, 1, WON",
            "Totals, over, 2.5, 1, 1, LOST",
            "Totals, under, 2.5, 1, 1, WON",
            "Totals, over, 2.0, 1, 1, PUSH",
            "Totals, under, 2.0, 2, 1, LOST",
            "Totals, over, 2.25, 1, 1, HALF_LOST",
            "Totals, over, 2.75, 2, 1, HALF_WON",
            "Totals, under, 2.75, 2, 1, HALF_LOST",
            "Goals Over/Under, over, 1.5, 1, 1, WON",
            // BTTS
            "Both Teams To Score, yes, null, 1, 1, WON",
            "Both Teams To Score, yes, null, 1, 0, LOST",
            "Both Teams Score, no, null, 0, 0, WON",
            // correct score
            "Correct Score, 2-1, null, 2, 1, WON",
            "Correct Score, 2-1, null, 1, 2, LOST",
            "Exact Score, 1:0, null, 1, 0, WON",
            // asian handicap (line is home perspective)
            "Spread, home, -0.5, 1, 0, WON",
            "Spread, home, -0.5, 1, 1, LOST",
            "Spread, away, -0.5, 1, 1, WON",
            "Spread, home, -1, 2, 1, PUSH",
            "Spread, away, -1, 2, 1, PUSH",
            "Spread, home, -1, 3, 1, WON",
            "Spread, home, -0.25, 1, 1, HALF_LOST",
            "Spread, away, -0.25, 1, 1, HALF_WON",
            "Spread, home, -0.75, 2, 1, HALF_WON",
            "Asian Handicap, away, +1.5, 1, 2, LOST", // home +1.5: 2.5 vs 2
            "Asian Handicap, away, -1.5, 1, 3, WON",  // home -1.5: -0.5 vs 3
            // markets we cannot settle from the FT score are VOID, never silently lost
            "Totals HT, over, 0.5, 2, 1, VOID",
            "First Half Winner, home, null, 2, 1, VOID", // no half-time score
            "Corners Totals, over, 9.5, 2, 1, VOID",
            "Spread HT, home, -0.5, 2, 1, VOID",
            // malformed data
            "Totals, over, null, 2, 1, VOID",
            "ML, banana, null, 2, 1, VOID",
    })
    void settles(String market, String outcome, String line, int home, int away, SettlementResult expected) {
        assertThat(evaluator.settle(market, outcome, line, home, away)).isEqualTo(expected);
    }

    @Test
    void cancelledMatchIsVoid() {
        Match match = Match.builder().status(MatchStatus.CANCELLED).build();
        CouponSelection selection = CouponSelection.builder().marketName("ML").outcome("home").build();
        assertThat(evaluator.settle(selection, match)).isEqualTo(SettlementResult.VOID);
    }

    @Test
    void multipliers() {
        BigDecimal odds = new BigDecimal("2.00");
        assertThat(SettlementResult.WON.multiplier(odds)).isEqualByComparingTo("2.00");
        assertThat(SettlementResult.LOST.multiplier(odds)).isEqualByComparingTo("0");
        assertThat(SettlementResult.PUSH.multiplier(odds)).isEqualByComparingTo("1");
        assertThat(SettlementResult.VOID.multiplier(odds)).isEqualByComparingTo("1");
        assertThat(SettlementResult.HALF_WON.multiplier(odds)).isEqualByComparingTo("1.5");
        assertThat(SettlementResult.HALF_LOST.multiplier(odds)).isEqualByComparingTo("0.5");
    }

    @Test
    void classifyIsExact() {
        assertThat(MarketType.classify("ML")).isEqualTo(MarketType.MATCH_WINNER);
        assertThat(MarketType.classify(" totals ")).isEqualTo(MarketType.OVER_UNDER);
        assertThat(MarketType.classify("Totals HT")).isEqualTo(MarketType.UNSUPPORTED);
        assertThat(MarketType.classify(null)).isEqualTo(MarketType.UNSUPPORTED);
    }

    @ParameterizedTest(name = "{0} {1} {2} @ {3}-{4} (HT {5}-{6}) => {7}")
    @CsvSource(nullValues = "null", value = {
            // half winners: FT 3-1, HT 0-1 => 2nd half 3-0
            "First Half Winner, away, null, 3, 1, 0, 1, WON",
            "Second Half Winner, home, null, 3, 1, 0, 1, WON",
            "Second Half Winner, draw, null, 3, 1, 0, 1, LOST",
            "Double Chance - First Half, x2, null, 3, 1, 0, 1, WON",
            "HT/FT Double, away/home, null, 3, 1, 0, 1, WON",
            "HT/FT Double, draw/home, null, 3, 1, 0, 1, LOST",
            // half totals
            "Goals Over/Under First Half, over, 0.5, 3, 1, 0, 1, WON",
            "Goals Over/Under - Second Half, over, 2.5, 3, 1, 0, 1, WON",
            "Goal Line (1st Half), under, 1.25, 3, 1, 0, 1, HALF_WON", // 1 goal: under 1 push + under 1.5 won
            "Both Teams Score - First Half, no, null, 3, 1, 0, 1, WON",
            "Both Teams To Score - Second Half, yes, null, 3, 1, 0, 1, LOST",
            "Correct Score - First Half, 0:1, null, 3, 1, 0, 1, WON",
            "Asian Handicap First Half, home, +0.5, 3, 1, 0, 1, LOST",
            "Odd/Even - First Half, odd, null, 3, 1, 0, 1, WON",
            "Odd/Even - Second Half, even, null, 3, 1, 0, 1, LOST",
            "Exact Goals Number - First Half, 1, null, 3, 1, 0, 1, WON",
            "Second Half Exact Goals Number, 3, null, 3, 1, 0, 1, WON",
            "RTG_H1, away/under, 1.5, 3, 1, 0, 1, WON",
            // halves
            "Win Both Halves, home, null, 3, 1, 0, 1, LOST",
            "To Win Either Half, home, null, 3, 1, 0, 1, WON",
            "To Win Either Half, away, null, 3, 1, 0, 1, WON",
            "To Score In Both Halves By Teams, home, null, 3, 1, 0, 1, LOST",
            "To Score In Both Halves By Teams, home, null, 3, 1, 1, 0, WON",
            "Highest Scoring Half, second, null, 3, 1, 0, 1, WON",
            "Highest Scoring Half, equal, null, 1, 1, 1, 0, WON",
            "Home Highest Scoring Half, second, null, 3, 1, 0, 1, WON",
            "Away Highest Scoring Half, first, null, 3, 1, 0, 1, WON",
            // full-time markets new in this version (HT not needed)
            "Home/Away, home, null, 1, 1, null, null, PUSH",
            "Home/Away, away, null, 0, 2, null, null, WON",
            "Handicap Result, home, -1, 2, 1, null, null, LOST",
            "Handicap Result, draw, -1, 2, 1, null, null, WON",
            "Handicap Result, away, -1, 1, 1, null, null, WON",
            "Handicap Result, home, +1, 1, 1, null, null, WON",
            "Handicap Result, home, -0.5, 1, 1, null, null, VOID",
            "Handicap Result - First Half, draw, -1, 3, 1, 1, 0, WON",
            "Total - Home, over, 1.5, 2, 0, null, null, WON",
            "Total - Away, under, 0.5, 2, 0, null, null, WON",
            "Odd/Even, even, null, 2, 0, null, null, WON",
            "Home Odd/Even, odd, null, 2, 1, null, null, LOST",
            "Away Odd/Even, odd, null, 2, 1, null, null, WON",
            "Exact Goals Number, 3, null, 2, 1, null, null, WON",
            "Exact Goals Number, 7+, null, 5, 2, null, null, WON",
            "Exact Goals Number, 7+, null, 5, 1, null, null, LOST",
            "Number Of Goals In Match, 0..1, null, 1, 0, null, null, WON",
            "Number Of Goals In Match, 2..3, null, 1, 0, null, null, LOST",
            "Home Team Exact Goals Number, 3+, null, 4, 0, null, null, WON",
            "Away Team Exact Goals Number, 0, null, 4, 0, null, null, WON",
            "Clean Sheet - Home, yes, null, 4, 0, null, null, WON",
            "Clean Sheet - Away, yes, null, 4, 0, null, null, LOST",
            "Win To Nil, home, null, 4, 0, null, null, WON",
            "Win To Nil, home, null, 4, 1, null, null, LOST",
            "Win To Nil, away, null, 0, 0, null, null, LOST",
            "Results/Both Teams Score, home/yes, null, 2, 1, null, null, WON",
            "Results/Both Teams Score, home/no, null, 2, 1, null, null, LOST",
            "Results/Both Teams Score, draw/no, null, 0, 0, null, null, WON",
            "Result/Total Goals, home/over, 2.5, 2, 1, null, null, WON",
            "Result/Total Goals, home/over, 2.5, 2, 0, null, null, LOST",
            "Result/Total Goals, draw/under, 2.5, 1, 1, null, null, WON",
            "Total Goals/Both Teams To Score, over/yes, 2.5, 2, 1, null, null, WON",
            "Total Goals/Both Teams To Score, under/no, 2.5, 2, 0, null, null, WON",
            "Winning Margin, home:1, null, 2, 1, null, null, WON",
            "Winning Margin, away:4+, null, 0, 5, null, null, WON",
            "Winning Margin, away:4+, null, 0, 3, null, null, LOST",
            "Winning Margin, score_draw, null, 1, 1, null, null, WON",
            "Winning Margin, score_draw, null, 0, 0, null, null, LOST",
            "Winning Margin, no_score_draw, null, 0, 0, null, null, WON",
            "Goal Line, over, 2.75, 2, 1, null, null, HALF_WON",
            // inconsistent half-time score (more than full time) is treated as missing
            "First Half Winner, home, null, 1, 0, 2, 0, VOID",
    })
    void settlesWithHalfTime(String market, String outcome, String line, int home, int away,
                             Integer htHome, Integer htAway, SettlementResult expected) {
        var score = new OddsSelectionEvaluator.FinalScore(home, away, htHome, htAway);
        assertThat(evaluator.settle(market, outcome, line, score)).isEqualTo(expected);
    }
}
