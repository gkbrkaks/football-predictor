package com.ninetyduel.dto.response;

import com.ninetyduel.enums.PeriodType;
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
