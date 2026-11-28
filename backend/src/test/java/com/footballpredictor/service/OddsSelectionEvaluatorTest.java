package com.footballpredictor.service;

import com.footballpredictor.entity.CouponSelection;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.SettlementResult;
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
}
