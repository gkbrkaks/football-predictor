package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LeaderboardEntryResponse {
    private int rank;
    private Long userId;
    private String username;
    private int totalPoints;
    /** Relation to the viewer: SELF, FRIEND, OUTGOING, INCOMING, NONE, UNAVAILABLE (deleted / blocked). */
    private String relation;
    /** Pending request from this player to the viewer (relation INCOMING), to accept in one tap. */
    private Long friendRequestId;
    /** Shows the premium badge next to the name. */
    private boolean premium;
}
