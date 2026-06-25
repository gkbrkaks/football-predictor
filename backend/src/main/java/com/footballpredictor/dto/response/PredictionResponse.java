package com.footballpredictor.dto.response;

import com.footballpredictor.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class PredictionResponse {
    private Long id;
    private Long matchId;
    private String homeTeam;
    private String awayTeam;
    private PredictionPick pick;
    private int points;
    private boolean submitted;
    private boolean scored;
    private boolean locked;
    private Instant createdAt;
}
