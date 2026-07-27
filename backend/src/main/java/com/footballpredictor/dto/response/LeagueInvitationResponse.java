package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LeagueInvitationResponse {
  private Long id;
  private Long leagueId;
  private String leagueName;
  private String leagueDescription;
  private Long inviterId;
  private String inviterUsername;
  private String inviterDisplayName;
  private String status;
  private Instant expiresAt;
  private Instant createdAt;
  private boolean expired;
}
