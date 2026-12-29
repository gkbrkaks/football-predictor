package com.ninetyduel.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class FriendProfileResponse {
  private Long id;
  private String username;
  private String displayName;
  private String avatarUrl;
  private String publicUserCode;
  private Integer globalRank;
  private int totalPoints;
  private int friendCount;
  private boolean friend;
  private boolean pendingOutgoing;
  private boolean pendingIncoming;
  private boolean blocked;
  private List<LeagueResponse> sharedLeagues;
  private Instant friendsSince;
  /** Always true now (coupons can no longer be hidden); kept for older apps. */
  private boolean couponsShared;
  private int level;
  /** Coupon statistics, visible to everyone. */
  private PublicStatsResponse stats;
  /** How many players follow this player (who they are is not shown). */
  private long followerCount;
  /** The viewer follows this player (premium). */
  private boolean following;
  /** Shows the premium badge next to the name. */
  private boolean premium;
}
