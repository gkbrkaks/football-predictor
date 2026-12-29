package com.ninetyduel.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/** Coupon statistics shown on every player's profile. */
@Data
@Builder
public class PublicStatsResponse {
    private Period last30Days;
    private Period allTime;

    @Data
    @Builder
    public static class Period {
        private int coupons;
        private int won;
        private int lost;
        private int pending;
        /** Won / (won + lost), %; null before the first settled coupon. */
        private Double couponWinRate;
        /** Correct picks / settled picks, %; null before the first settled pick. */
        private Double pickAccuracy;
        /** Average effective odds of won coupons; null before the first win. */
        private BigDecimal avgWonOdds;
        /** Market type with the best accuracy (at least 3 settled picks); last 30 days only. */
        private String bestMarketType;
        private Double bestMarketAccuracy;
    }
}
