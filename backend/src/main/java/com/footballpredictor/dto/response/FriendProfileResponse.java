package com.footballpredictor.dto.response;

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
  /** The friend lets friends with premium see their coupons. */
  private boolean couponsShared;
  /** Shows the premium badge next to the name. */
  private boolean premium;
}
