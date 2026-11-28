package com.footballpredictor.enums;

import java.math.BigDecimal;
import java.math.RoundingMode;

public enum SettlementResult {
    WON,
    LOST,
    /** Line hit exactly (e.g. Over 2.0 with 2 goals): stake returned. */
    PUSH,
    /** Match cancelled/abandoned or market not settleable: stake returned. */
    VOID,
    /** Asian quarter line: half stake won, half returned. */
    HALF_WON,
    /** Asian quarter line: half stake lost, half returned. */
    HALF_LOST;

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    /** Factor this selection contributes to the coupon's combined odds. */
    public BigDecimal multiplier(BigDecimal odds) {
        BigDecimal o = odds != null ? odds : BigDecimal.ONE;
        return switch (this) {
            case WON -> o;
            case LOST -> BigDecimal.ZERO;
            case PUSH, VOID -> BigDecimal.ONE;
            case HALF_WON -> o.add(BigDecimal.ONE).divide(TWO, 6, RoundingMode.HALF_UP);
            case HALF_LOST -> new BigDecimal("0.5");
        };
    }

    public boolean isWinning() {
        return this == WON || this == HALF_WON;
    }

    /** Combines the two halves of a split (quarter) line. */
    static SettlementResult combine(SettlementResult a, SettlementResult b) {
        if (a == b) {
            return a;
        }
        if ((a == WON && b == PUSH) || (a == PUSH && b == WON)) {
            return HALF_WON;
        }
        if ((a == LOST && b == PUSH) || (a == PUSH && b == LOST)) {
            return HALF_LOST;
        }
        // WON + LOST cannot happen for adjacent quarter lines; treat conservatively
        return PUSH;
    }

    public static SettlementResult combineHalves(SettlementResult a, SettlementResult b) {
        return combine(a, b);
    }
}
