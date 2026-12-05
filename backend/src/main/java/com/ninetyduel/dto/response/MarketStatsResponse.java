package com.ninetyduel.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** Premium: the user's own hit rate per bet type over the last {@code days} days of coupons. */
@Data
@Builder
public class MarketStatsResponse {
    private int days;
    private Instant since;
    /** All bet types together. */
    private Row total;
    /** One row per bet type, most played first. */
    private List<Row> markets;

    @Data
    @Builder
    public static class Row {
        /** MarketType name, e.g. MATCH_WINNER, HT_FT. */
        private String marketType;
        /** Provider name of the market (for display), e.g. "Match Winner". */
        private String marketName;
        /** Settled picks that count: won + lost (void and push are left out). */
        private int played;
        /** Won picks (half-won asian lines count as won). */
        private int won;
        private int lost;
        /** Void or push: stake returned, not counted in the hit rate. */
        private int refunded;
        /** Picks whose match has not been settled yet. */
        private int pending;
        /** 0-100, one decimal; null when nothing was settled yet. */
        private Double accuracy;
    }
}
