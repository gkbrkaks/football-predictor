package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class FriendResponse {
    private Long userId;
    private String username;
    private String displayName;
    private String avatarUrl;
    private String publicUserCode;
    private Instant friendsSince;
    /** Shows the premium badge next to the name. */
    private boolean premium;
}
