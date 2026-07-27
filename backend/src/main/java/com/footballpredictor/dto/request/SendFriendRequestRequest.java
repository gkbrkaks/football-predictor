package com.footballpredictor.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SendFriendRequestRequest {
  /** Target user id (optional if publicUserCode is set). */
  private Long userId;

  /** Target public code e.g. GP-482913 (optional if userId is set). */
  private String publicUserCode;
}
