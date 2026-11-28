package com.footballpredictor.dto.response;

import com.footballpredictor.enums.PredictionPick;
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
    private com.footballpredictor.enums.SettlementResult settlement;
}
