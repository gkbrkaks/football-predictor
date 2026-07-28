package com.footballpredictor.service.football;

import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ExternalMatchDto {
    private String externalId;
    private String homeTeam;
    private String awayTeam;
    private Instant kickoffAt;
    private MatchStatus status;
    private Integer homeScore;
    private Integer awayScore;
    private PredictionPick result;
}
