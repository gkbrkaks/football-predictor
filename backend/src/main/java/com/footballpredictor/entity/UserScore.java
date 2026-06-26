package com.footballpredictor.entity;

import com.footballpredictor.enums.PeriodType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "user_scores", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "league_id", "period_type", "period_key"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "league_id", nullable = false)
    private League league;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false, length = 20)
    private PeriodType periodType = PeriodType.ALL_TIME;

    @Column(name = "period_key", nullable = false, length = 20)
    private String periodKey = "";

    @Column(name = "total_points", nullable = false)
    private int totalPoints = 0;

    @Column(name = "rank")
    private Integer rank;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
