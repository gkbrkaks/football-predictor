package com.footballpredictor.service.push;

import com.footballpredictor.entity.User;
import com.footballpredictor.enums.NotificationType;

import java.util.Optional;

/** Push categories the user can switch off one by one. Other notification types stay in-app only. */
public enum PushCategory {
    COUPONS, CREDITS, FRIENDS, LEAGUES;

    public static Optional<PushCategory> of(NotificationType type) {
        return Optional.ofNullable(switch (type) {
            case MATCH_RESULT -> COUPONS;
            case CREDIT_REFILL -> CREDITS;
            case FRIEND_REQUEST, FRIEND_ACCEPTED -> FRIENDS;
            case LEAGUE_INVITE, LEAGUE_INVITATION, LEAGUE_INVITATION_ACCEPTED, LEAGUE_INVITATION_REJECTED,
                 LEAGUE_OWNERSHIP -> LEAGUES;
            case ACHIEVEMENT, WEEKLY_BONUS, SEASON_REWARD, SYSTEM -> null;
        });
    }

    public boolean enabledFor(User user) {
        return switch (this) {
            case COUPONS -> user.isPushCoupons();
            case CREDITS -> user.isPushCredits();
            case FRIENDS -> user.isPushFriends();
            case LEAGUES -> user.isPushLeagues();
        };
    }
}
