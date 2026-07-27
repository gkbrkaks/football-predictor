package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class HomeSummaryResponse {
    private LeagueCardSummary global;
    private LeagueCardSummary privateLeague;
    private LeagueCardSummary publicLeague;
}
