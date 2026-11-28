package com.footballpredictor.dto.response;

import com.footballpredictor.enums.LeagueMemberRole;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LeagueMemberResponse {
    private Long userId;
    private String username;
    private LeagueMemberRole role;
    private int totalPoints;
    private Integer rank;
    private Instant joinedAt;
    /** Shows the premium badge next to the name. */
    private boolean premium;
}
