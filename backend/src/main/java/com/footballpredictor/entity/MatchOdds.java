package com.footballpredictor.entity;

import com.footballpredictor.enums.MarketType;
import com.footballpredictor.enums.PredictionPick;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/** One priced selection of a match (normalised odds; replaces the odds_json blob). */
@Entity
@Table(name = "match_odds", uniqueConstraints = {
        @UniqueConstraint(name = "uq_match_odds_selection", columnNames = {"match_id", "selection_key"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatchOdds {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "selection_key", nullable = false, length = 200)
    private String selectionKey;

    @Column(nullable = false, length = 100)
    private String bookmaker;

    @Column(name = "market_name", nullable = false, length = 100)
    private String marketName;

    @Enumerated(EnumType.STRING)
    @Column(name = "market_type", nullable = false, length = 30)
    private MarketType marketType;

    @Column(nullable = false, length = 50)
    private String outcome;

    @Column(name = "line_value", length = 50)
    private String lineValue;

    @Column(length = 300)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(length = 1, columnDefinition = "varchar(1)")
    private PredictionPick pick;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal odds;

    /** Price before the last change, for odds movement indicators. */
    @Column(name = "previous_odds", precision = 12, scale = 4)
    private BigDecimal previousOdds;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;
}
