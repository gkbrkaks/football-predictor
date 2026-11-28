package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ProfileMeResponse {
  private Long id;
  private String username;
  private String displayName;
  private String email;
  private String avatarUrl;
  private String publicUserCode;
  private boolean searchableByCode;
  private int friendCount;
  private long incomingFriendRequestCount;
  private long outgoingFriendRequestCount;
  private long incomingLeagueInvitationCount;
  private long unreadNotificationCount;
  private int xp;
  private int level;
  private Integer globalRank;
  private int totalPoints;
  private Instant memberSince;
  /** Shows the premium badge next to the name. */
  private boolean premium;
}
