package com.footballpredictor.dto.response;

import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class MatchResponse {
    private Long id;
    private String homeTeam;
    private String awayTeam;
    private Instant kickoffAt;
    private MatchStatus status;
    private Integer homeScore;
    private Integer awayScore;
    private PredictionPick result;
    private PredictionPick userPick;
    private boolean predictionLocked;
    private boolean submitted;
    private MlOddsSummaryResponse mlOdds;
    private String competitionName;
    private String competitionCountry;
    private String competitionId;
    private String competitionLogo;
    private String competitionFlag;
    /** Position of the league in the configured league list (lower = shown first); null if not configured. */
    private Integer competitionOrder;
    private String homeLogo;
    private String awayLogo;
}
