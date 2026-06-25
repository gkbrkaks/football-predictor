package com.footballpredictor.dto.request;

import com.footballpredictor.enums.PredictionPick;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PredictionRequest {
    @NotNull
    private Long matchId;
    @NotNull
    private PredictionPick pick;
}
