package com.ninetyduel.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "user_stats")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserStats {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "total_predictions", nullable = false)
    private int totalPredictions = 0;

    @Column(name = "correct_predictions", nullable = false)
    private int correctPredictions = 0;

    @Column(name = "exact_score_predictions", nullable = false)
    private int exactScorePredictions = 0;

    @Column(name = "total_points_earned", nullable = false)
    private int totalPointsEarned = 0;

    @Column(name = "current_streak", nullable = false)
    private int currentStreak = 0;

    @Column(name = "best_streak", nullable = false)
    private int bestStreak = 0;

    @Column(name = "weekly_bonuses", nullable = false)
    private int weeklyBonuses = 0;

    /** All-time coupon counters (coupon history itself is purged after 30 days). */
    @Column(name = "coupons_submitted", nullable = false)
    private int couponsSubmitted = 0;

    @Column(name = "coupons_won", nullable = false)
    private int couponsWon = 0;

    @Column(name = "coupons_lost", nullable = false)
    private int couponsLost = 0;

    @Column(name = "selections_won", nullable = false)
    private int selectionsWon = 0;

    @Column(name = "selections_lost", nullable = false)
    private int selectionsLost = 0;

    /** Sum and count of the effective odds of won coupons (average winning odds on profiles). */
    @Column(name = "won_odds_sum", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private java.math.BigDecimal wonOddsSum = java.math.BigDecimal.ZERO;

    @Column(name = "won_odds_count", nullable = false)
    private int wonOddsCount = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public double getAccuracyRate() {
        if (totalPredictions == 0) {
            return 0.0;
        }
        return (double) correctPredictions / totalPredictions * 100.0;
    }
}
