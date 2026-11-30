package com.ninetyduel.dto.response;

import com.ninetyduel.enums.PredictionPick;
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
    private Integer predictedHomeScore;
    private Integer predictedAwayScore;
    private Integer matchHomeScore;
    private Integer matchAwayScore;
    private PredictionPick matchResult;
    private int points;
    private boolean submitted;
    private boolean scored;
    private boolean locked;
    private Integer stakeAmount;
    private Instant createdAt;
}
