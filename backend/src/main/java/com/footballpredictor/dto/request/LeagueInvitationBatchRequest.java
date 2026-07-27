package com.footballpredictor.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class LeagueInvitationBatchRequest {
  @NotEmpty
  private List<Long> invitedUserIds;
}
