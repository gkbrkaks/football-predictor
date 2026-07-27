package com.footballpredictor.dto.request;

import com.footballpredictor.enums.PredictionPick;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CouponSelectionRequest {
    @NotNull
    private Long matchId;
    @NotNull
    private PredictionPick pick;
    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
}
