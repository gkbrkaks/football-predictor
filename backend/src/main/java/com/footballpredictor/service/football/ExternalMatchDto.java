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

    // optional metadata (filled by providers that have it)
    private String competitionExternalId;
    private String competitionName;
    private String competitionCountry;
    private Integer competitionSeason;
    private String competitionLogo;
    private String competitionFlag;
    private String homeLogo;
    private String awayLogo;
}
