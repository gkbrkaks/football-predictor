package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class HomeSummaryResponse {
    private LeagueCardSummary global;
    /** First private league (or an empty card with create/join actions); kept for older app versions. */
    private LeagueCardSummary privateLeague;
    /** First public league (or an empty card); kept for older app versions. */
    private LeagueCardSummary publicLeague;
    /** All private leagues of the user (premium users can have several). */
    private java.util.List<LeagueCardSummary> privateLeagues;
    private java.util.List<LeagueCardSummary> publicLeagues;
    private boolean premium;
    /** Whether the user may still create/join one more league of the type (false = paywall). */
    private boolean canAddPrivate;
    private boolean canAddPublic;
}
