package com.footballpredictor.dto.request;

import com.footballpredictor.enums.PredictionPick;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PredictionRequest {
    @NotNull
    private Long matchId;
    @NotNull
    private PredictionPick pick;
    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
    /** Tek maç tahmininde kupon kredisi (min 100). Batch submit'te batch seviyesinde gönderilir. */
    @Min(100)
    private Integer stakeAmount;
}
