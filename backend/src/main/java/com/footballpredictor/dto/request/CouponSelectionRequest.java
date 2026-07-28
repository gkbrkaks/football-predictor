package com.footballpredictor.dto.request;

import com.footballpredictor.enums.PredictionPick;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CouponSelectionRequest {
    @NotNull
    private Long matchId;

    private PredictionPick pick;

    @NotBlank
    private String selectionKey;

    @NotBlank
    private String marketName;

    @NotBlank
    private String bookmaker;

    @NotBlank
    private String selectionLabel;

    @NotBlank
    private String outcome;

    private String lineValue;

    @NotNull
    @DecimalMin("1.01")
    private BigDecimal odds;

    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
}
