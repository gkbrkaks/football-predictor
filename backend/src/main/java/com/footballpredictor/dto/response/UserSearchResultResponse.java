package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserSearchResultResponse {
  private Long id;
  private String username;
  private String displayName;
  private String avatarUrl;
  private String publicUserCode;
  private boolean friend;
  private boolean pendingOutgoing;
  private boolean pendingIncoming;
  private boolean blocked;
}
