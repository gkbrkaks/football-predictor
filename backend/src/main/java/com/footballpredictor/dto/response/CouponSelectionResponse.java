package com.footballpredictor.dto.response;

import com.footballpredictor.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CouponSelectionResponse {
    private Long id;
    private Long matchId;
    private String homeTeam;
    private String awayTeam;
    private PredictionPick pick;
    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
    private int points;
    private boolean scored;
}
