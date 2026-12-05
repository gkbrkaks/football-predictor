package com.ninetyduel.entity;

import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.PredictionPick;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "matches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", length = 100)
    private String externalId;

    /** Provider that owns {@link #externalId} (api-football, odds-api, legacy, ...). */
    @Column(name = "data_provider", length = 30)
    private String dataProvider;

    @Column(name = "home_team", nullable = false, length = 100)
    private String homeTeam;

    @Column(name = "away_team", nullable = false, length = 100)
    private String awayTeam;

    @Column(name = "kickoff_at", nullable = false)
    private Instant kickoffAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.SCHEDULED;

    @Column(name = "home_score")
    private Integer homeScore;

    @Column(name = "away_score")
    private Integer awayScore;

    /** Half-time score; null when the provider did not report it (half-based markets are then void). */
    @Column(name = "ht_home_score")
    private Integer htHomeScore;

    @Column(name = "ht_away_score")
    private Integer htAwayScore;

    @Enumerated(EnumType.STRING)
    @Column(length = 1, columnDefinition = "varchar(1)")
    private PredictionPick result;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @Column(name = "match_week")
    private Integer matchWeek;

    @Column(name = "odds_json", columnDefinition = "TEXT")
    private String oddsJson;

    @Column(name = "odds_fetched_at")
    private Instant oddsFetchedAt;

    @Column(name = "ml_odds_json", columnDefinition = "TEXT")
    private String mlOddsJson;

    @Column(name = "competition_external_id", length = 50)
    private String competitionExternalId;

    @Column(name = "competition_name", length = 100)
    private String competitionName;

    @Column(name = "competition_country", length = 100)
    private String competitionCountry;

    @Column(name = "competition_season")
    private Integer competitionSeason;

    @Column(name = "competition_logo", length = 255)
    private String competitionLogo;

    /** Country flag of the competition (null for international competitions). */
    @Column(name = "competition_flag", length = 255)
    private String competitionFlag;

    @Column(name = "home_logo", length = 255)
    private String homeLogo;

    @Column(name = "away_logo", length = 255)
    private String awayLogo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean hasStarted() {
        return status == MatchStatus.LIVE
                || status == MatchStatus.FINISHED
                || Instant.now().isAfter(kickoffAt);
    }
}
