package com.ninetyduel.service;

import com.ninetyduel.dto.response.CouponSelectionResponse;
import com.ninetyduel.enums.SettlementResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CouponPotentialPointsTest {

    private static CouponSelectionResponse open(String odds) {
        return CouponSelectionResponse.builder().odds(new BigDecimal(odds)).scored(false).build();
    }

    private static CouponSelectionResponse settled(String odds, SettlementResult r) {
        return CouponSelectionResponse.builder().odds(new BigDecimal(odds)).scored(true).settlement(r).build();
    }

    @Test
    void openSelectionsCountAsWonAndSettledOnesAtTheirResult() {
        // nothing played yet: 100 x 2.10 x 3.55 = 745.5 -> 746 (same as the coupon slip)
        assertThat(CouponService.potentialPoints(100, List.of(open("2.10"), open("3.55")))).isEqualTo(746);
        // first match won, second still open
        assertThat(CouponService.potentialPoints(100, List.of(settled("2.10", SettlementResult.WON), open("3.55"))))
                .isEqualTo(746);
        // first match void (postponed): only the open one counts
        assertThat(CouponService.potentialPoints(100, List.of(settled("2.10", SettlementResult.VOID), open("3.55"))))
                .isEqualTo(355);
        // half won on a quarter line: (1.90 + 1) / 2 = 1.45
        assertThat(CouponService.potentialPoints(200, List.of(settled("1.90", SettlementResult.HALF_WON), open("2.00"))))
                .isEqualTo(580);
    }
}
