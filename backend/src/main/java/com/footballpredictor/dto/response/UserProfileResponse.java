package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class UserProfileResponse {
    private Long id;
    private String username;
    private String email;
    private String avatarUrl;
    private int xp;
    private int level;
    private int totalPoints;
    private Integer rank;
    private UserStatsResponse stats;
    private List<AchievementResponse> achievements;
    private List<BadgeResponse> badges;
    private Instant memberSince;
}
