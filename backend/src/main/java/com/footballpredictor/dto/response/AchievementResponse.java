package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class AchievementResponse {
    private Long id;
    private String code;
    private String name;
    private String description;
    private String category;
    private int xpReward;
    private String icon;
    private boolean earned;
    private Instant earnedAt;
}
