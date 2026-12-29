package com.ninetyduel.dto.response;

import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.LeagueType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LeagueResponse {
    private Long id;
    private String name;
    private String description;
    private String season;
    private LeagueType leagueType;
    private String inviteCode;
    private int memberCount;
    private int maxMembers;
    private LeagueMemberRole myRole;
    private Long ownerId;
    private String ownerUsername;
    private Instant createdAt;
    /** Over the free limit after premium ended: visible, but no new coupons. */
    private boolean readOnly;

    /** Member who may leave (not the owner, not the global league). */
    private boolean canLeave;
    /** Free plan: days without a new league of this type after leaving; null for premium. */
    private Integer leaveCooldownDays;
    /** Leaving would leave no active league of this type until the active-league change cooldown ends. */
    private boolean leaveVacatesActive;
    private int activeChangeDays;
    /** The owner removed this user: they cannot join again. */
    private boolean removedFromLeague;
}
