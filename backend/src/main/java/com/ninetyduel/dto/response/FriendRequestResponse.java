package com.ninetyduel.dto.response;

import com.ninetyduel.enums.FriendRequestStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class FriendRequestResponse {
  private Long id;
  private Long userId;
  private String username;
  private String displayName;
  private String avatarUrl;
  private String publicUserCode;
  private FriendRequestStatus status;
  private Instant createdAt;
  private Instant respondedAt;
}
