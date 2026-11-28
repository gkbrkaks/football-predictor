package com.footballpredictor.dto.response;

import com.footballpredictor.enums.PredictionPick;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OddsOptionResponse {
    private String key;
    private String bookmaker;
    private String marketName;
    private String label;
    private String outcome;
    private String lineValue;
    private BigDecimal odds;
    private PredictionPick pick;
    /** Previous price when the odds moved, otherwise null. */
    private BigDecimal previousOdds;
}
