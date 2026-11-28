package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LeaderboardEntryResponse {
    private int rank;
    private Long userId;
    private String username;
    private int totalPoints;
    /** Shows the premium badge next to the name. */
    private boolean premium;
}
