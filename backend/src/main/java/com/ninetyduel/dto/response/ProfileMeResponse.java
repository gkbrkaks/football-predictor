package com.ninetyduel.dto.response;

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
  /** Friends with premium may see my coupons. */
  private boolean shareCoupons;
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
  /** When the username may be changed again; null = now. */
  private Instant usernameChangeAvailableAt;
}
