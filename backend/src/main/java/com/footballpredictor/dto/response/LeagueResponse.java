package com.footballpredictor.dto.response;

import com.footballpredictor.enums.LeagueMemberRole;
import com.footballpredictor.enums.LeagueType;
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
}
