package com.footballpredictor.dto.request;

import com.footballpredictor.enums.PredictionPick;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Only {@code matchId}, {@code selectionKey} and {@code odds} are trusted inputs.
 * The market, outcome, line and final odds are resolved server-side from the stored odds;
 * {@code odds} is the price the user saw and is only used to detect odds changes.
 * The remaining fields are accepted for backwards compatibility and ignored.
 */
@Data
public class CouponSelectionRequest {
    @NotNull
    private Long matchId;

    @NotBlank
    private String selectionKey;

    @NotNull
    @DecimalMin("1.01")
    private BigDecimal odds;

    // ignored — resolved server-side
    private PredictionPick pick;
    // ignored — resolved server-side
    private String marketName;
    // ignored — resolved server-side
    private String bookmaker;
    // ignored — resolved server-side
    private String selectionLabel;
    // ignored — resolved server-side
    private String outcome;
    // ignored — resolved server-side
    private String lineValue;
    // ignored — resolved server-side
    private Integer predictedHomeScore;
    // ignored — resolved server-side
    private Integer predictedAwayScore;
}
