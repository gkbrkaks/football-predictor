package com.ninetyduel.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class FollowedUserResponse {
    private Long userId;
    private String username;
    private String avatarUrl;
    private boolean premium;
    private Instant followedAt;
}
