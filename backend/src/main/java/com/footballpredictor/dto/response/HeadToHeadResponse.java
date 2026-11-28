package com.footballpredictor.dto.response;

import com.footballpredictor.enums.SettlementResult;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** Premium: compares the viewer with a friend on settled coupon selections. */
@Data
@Builder
public class HeadToHeadResponse {
    private Side me;
    private Side friend;
    /** Finished matches both players had a settled pick on. */
    private int commonMatches;
    /** Common matches where only the viewer's pick won. */
    private int meAhead;
    /** Common matches where only the friend's pick won. */
    private int friendAhead;
    /** Common matches where both picks won or both lost. */
    private int draws;
    /** Latest common matches (max 10). */
    private List<CommonMatch> recent;

    @Data
    @Builder
    public static class Side {
        private Long userId;
        private String username;
        private boolean premium;
        private int totalPoints;
        private Integer globalRank;
        /** Settled picks, excluding void/push. */
        private int settledPicks;
        private int wonPicks;
        /** 0-100, one decimal. */
        private double hitRate;
        private int scoredCoupons;
        private int wonCoupons;
        private int couponPoints;
        /** Highest odds of a winning pick. */
        private Double bestWinningOdds;
    }

    @Data
    @Builder
    public static class CommonMatch {
        private Long matchId;
        private String homeTeam;
        private String awayTeam;
        private Instant kickoffAt;
        private Integer homeScore;
        private Integer awayScore;
        private String myPick;
        private SettlementResult myResult;
        private String friendPick;
        private SettlementResult friendResult;
    }
}
