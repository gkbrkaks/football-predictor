package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponse {
    private Long id;
    private String username;
    private String email;
    private int totalPoints;
    private Integer rank;
    private int xp;
    private int level;
    /** false: the app shows the one-time "no real money" info screen. */
    private boolean disclaimerAccepted;
}
