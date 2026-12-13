package com.ninetyduel.dto.response;

import com.ninetyduel.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class CouponSelectionResponse {
    private Long id;
    private Long matchId;
    private String homeTeam;
    private String awayTeam;
    private PredictionPick pick;
    private String bookmaker;
    private String marketName;
    private String selectionKey;
    private String selectionLabel;
    private String outcome;
    private String lineValue;
    private BigDecimal odds;
    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
    private int points;
    private boolean scored;
    private com.ninetyduel.enums.SettlementResult settlement;
    /** Match state and score, so a coupon shows how each match actually ended. */
    private com.ninetyduel.enums.MatchStatus matchStatus;
    private Integer homeScore;
    private Integer awayScore;
    private Integer htHomeScore;
    private Integer htAwayScore;
}
