package com.footballpredictor.entity;

import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.enums.SettlementResult;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "coupon_selections", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"coupon_id", "match_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponSelection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private Coupon coupon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Enumerated(EnumType.STRING)
    @Column(length = 1, columnDefinition = "varchar(1)")
    private PredictionPick pick;

    @Column(length = 100)
    private String bookmaker;

    @Column(name = "market_name", length = 100)
    private String marketName;

    @Column(name = "selection_key", length = 200)
    private String selectionKey;

    @Column(name = "selection_label", length = 300)
    private String selectionLabel;

    @Column(length = 50)
    private String outcome;

    @Column(name = "line_value", length = 50)
    private String lineValue;

    @Column(precision = 12, scale = 4)
    private BigDecimal odds;

    @Column(name = "predicted_home_score")
    private Integer predictedHomeScore;

    @Column(name = "predicted_away_score")
    private Integer predictedAwayScore;

    @Column(nullable = false)
    private int points;

    @Column(nullable = false)
    private boolean scored;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SettlementResult settlement;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
