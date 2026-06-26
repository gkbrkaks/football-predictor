package com.footballpredictor.dto.response;

import com.footballpredictor.enums.FriendshipStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class FriendResponse {
    private Long friendshipId;
    private Long userId;
    private String username;
    private FriendshipStatus status;
    private boolean incoming;
    private Instant createdAt;
}
