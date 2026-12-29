package com.ninetyduel.entity;

import com.ninetyduel.enums.LeagueType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Last time a free user changed which league of a type stays active. */
@Entity
@Table(name = "active_league_changes", uniqueConstraints = {
        @UniqueConstraint(name = "uq_active_league_changes", columnNames = {"user_id", "league_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActiveLeagueChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "league_type", nullable = false, length = 20)
    private LeagueType leagueType;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    /** The active league was left: no league of this type is active until the cooldown has passed. */
    @Column(nullable = false)
    @Builder.Default
    private boolean vacated = false;
}
