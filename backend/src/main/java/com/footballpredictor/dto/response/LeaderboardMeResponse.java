package com.footballpredictor.dto.response;

import com.footballpredictor.enums.PeriodType;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LeaderboardMeResponse {
    private Integer rank;
    private int totalPoints;
    private Long leagueId;
    private PeriodType periodType;
    private String periodKey;
}
