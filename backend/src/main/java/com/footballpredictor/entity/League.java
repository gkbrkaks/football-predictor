package com.footballpredictor.entity;

import com.footballpredictor.enums.LeagueType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "leagues")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class League {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 20)
    private String season;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "league_type", nullable = false, length = 20)
    private LeagueType leagueType = LeagueType.GLOBAL;

    @Column(name = "invite_code", unique = true, length = 20)
    private String inviteCode;

    @Column(length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season seasonRef;

    /** Player limit of private and public leagues (the global league is unlimited). */
    public static final int MAX_MEMBERS = 20;

    @Builder.Default
    @Column(name = "max_members", nullable = false)
    private int maxMembers = MAX_MEMBERS;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public boolean isGlobal() {
        return leagueType == LeagueType.GLOBAL;
    }
}
