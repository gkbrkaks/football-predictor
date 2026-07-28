package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class MatchOddsResponse {
    private Long matchId;
    private String eventId;
    private String home;
    private String away;
    private List<OddsMarketGroupResponse> markets;
}
