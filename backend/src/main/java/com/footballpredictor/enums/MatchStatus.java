package com.footballpredictor.enums;

public enum MatchStatus {
    SCHEDULED,
    LIVE,
    FINISHED,
    /** Kickoff moved; selections are voided if the match is not played within the grace period. */
    POSTPONED,
    CANCELLED,
    ABANDONED;

    /** Selections on matches in these states are settled as VOID (stake multiplier 1.0). */
    public boolean isVoid() {
        return this == CANCELLED || this == ABANDONED;
    }
}
