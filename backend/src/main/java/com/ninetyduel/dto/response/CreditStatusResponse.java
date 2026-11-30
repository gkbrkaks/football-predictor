package com.ninetyduel.dto.response;

import com.ninetyduel.enums.LeagueType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class CreditStatusResponse {
    private int credits;
    private int maxCredits;
    private int minStake;
    private LeagueType leagueType;
    private Long leagueId;
    private Long walletId;
    private Instant creditsRefreshedAt;
    private Instant nextRefreshAt;
    private long secondsUntilRefresh;
}
