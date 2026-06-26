package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserStatsResponse {
    private int totalPredictions;
    private int correctPredictions;
    private int exactScorePredictions;
    private int totalPointsEarned;
    private int currentStreak;
    private int bestStreak;
    private int weeklyBonuses;
    private double accuracyRate;
}
