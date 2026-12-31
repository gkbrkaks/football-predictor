package com.ninetyduel.service;

import com.ninetyduel.dto.response.ProfileMeResponse;
import com.ninetyduel.dto.request.UpdateSearchableRequest;
import com.ninetyduel.dto.response.UserSearchResultResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserScore;
import com.ninetyduel.enums.FriendRequestStatus;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.BlockedUserRepository;
import com.ninetyduel.repository.FriendRequestRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.repository.UserScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final UserScoreRepository userScoreRepository;
    private final FriendService friendService;
    private final LeagueInvitationService leagueInvitationService;
    private final NotificationService notificationService;
    private final FriendRequestRepository friendRequestRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final com.ninetyduel.service.premium.PremiumBadgeService premiumBadgeService;
    private final com.ninetyduel.service.auth.UsernamePolicy usernamePolicy;

    @Transactional(readOnly = true)
    public ProfileMeResponse getMyProfile(User user) {
        User fresh = userRepository.findById(user.getId()).orElseThrow();
        int totalPoints = userScoreRepository
                .findGlobalAllTimeByUserId(fresh.getId(), fresh.getLeague().getId())
                .map(UserScore::getTotalPoints)
                .orElse(0);
        Integer rank = userScoreRepository
                .findGlobalAllTimeByUserId(fresh.getId(), fresh.getLeague().getId())
                .map(userScoreRepository::liveRank)
                .orElse(null);

        return ProfileMeResponse.builder()
                .id(fresh.getId())
                .username(fresh.getUsername())
                .displayName(fresh.getDisplayName())
                .email(fresh.getEmail())
                .avatarUrl(fresh.getAvatarUrl())
                .publicUserCode(fresh.getPublicUserCode())
                .searchableByCode(fresh.isSearchableByCode())
                .shareCoupons(true)
                .friendCount((int) friendService.countFriends(fresh.getId()))
                .incomingFriendRequestCount(friendService.countIncomingPending(fresh))
                .outgoingFriendRequestCount(friendRequestRepository.countBySenderAndStatus(
                        fresh, FriendRequestStatus.PENDING))
                .incomingLeagueInvitationCount(leagueInvitationService.countIncomingPending(fresh))
                .unreadNotificationCount(notificationService.getUnreadCount(fresh))
                .xp(fresh.getXp())
                .level(fresh.getLevel())
                .globalRank(rank)
                .totalPoints(totalPoints)
                .memberSince(fresh.getCreatedAt())
                .premium(premiumBadgeService.isPremium(fresh.getId()))
                .usernameChangeAvailableAt(usernameChangeAvailableAt(fresh))
                .build();
    }


    static final java.time.Duration USERNAME_CHANGE_INTERVAL = java.time.Duration.ofDays(30);

    private static Instant usernameChangeAvailableAt(User user) {
        if (user.getUsernameChangedAt() == null) return null;
        Instant next = user.getUsernameChangedAt().plus(USERNAME_CHANGE_INTERVAL);
        return next.isAfter(Instant.now()) ? next : null;
    }

    /** New username, at most once every 30 days. The display name follows when it was the old username. */
    @Transactional
    public ProfileMeResponse changeUsername(User user, String requested) {
        User fresh = userRepository.findById(user.getId()).orElseThrow();
        String wanted = requested == null ? "" : requested.trim();
        if (wanted.equals(fresh.getUsername())) {
            return getMyProfile(fresh);
        }
        if (usernameChangeAvailableAt(fresh) != null) {
            throw new ApiException("Kullanıcı adını 30 günde bir değiştirebilirsin.", HttpStatus.TOO_MANY_REQUESTS);
        }
        String username = wanted.equalsIgnoreCase(fresh.getUsername())
                ? requireValidFormat(wanted)
                : usernamePolicy.requireValidAndFree(wanted);
        if (fresh.getUsername().equals(fresh.getDisplayName())) {
            fresh.setDisplayName(username);
        }
        fresh.setUsername(username);
        fresh.setUsernameChangedAt(Instant.now());
        userRepository.save(fresh);
        return getMyProfile(fresh);
    }

    private static String requireValidFormat(String username) {
        if (!com.ninetyduel.service.auth.UsernamePolicy.isValid(username)) {
            throw new ApiException("Kullanıcı adı 3-20 karakter olmalı; harf, rakam, nokta ve alt çizgi kullanabilirsin.",
                    HttpStatus.BAD_REQUEST);
        }
        return username;
    }

    @Transactional
    public ProfileMeResponse updateSearchable(User user, UpdateSearchableRequest request) {
        User fresh = userRepository.findById(user.getId()).orElseThrow();
        fresh.setSearchableByCode(request.isSearchableByCode());
        userRepository.save(fresh);
        return getMyProfile(fresh);
    }

    @Transactional(readOnly = true)
    public UserSearchResultResponse getByPublicCode(User viewer, String publicUserCode) {
        User target = userRepository.findByPublicUserCode(publicUserCode.trim().toUpperCase())
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (!target.isSearchableByCode() && !target.getId().equals(viewer.getId())) {
            throw new ApiException("Bu kullanıcı kod ile bulunamaz", HttpStatus.NOT_FOUND);
        }
        return toSearchResult(viewer, target);
    }

    private UserSearchResultResponse toSearchResult(User viewer, User target) {
        boolean friend = friendService.areFriends(viewer.getId(), target.getId());
        var pending = friendRequestRepository.findPendingBetween(viewer.getId(), target.getId());
        return UserSearchResultResponse.builder()
                .id(target.getId())
                .username(target.getUsername())
                .displayName(target.getDisplayName())
                .avatarUrl(target.getAvatarUrl())
                .publicUserCode(target.getPublicUserCode())
                .friend(friend)
                .pendingOutgoing(pending.map(p -> p.getSender().getId().equals(viewer.getId())).orElse(false))
                .pendingIncoming(pending.map(p -> p.getReceiver().getId().equals(viewer.getId())).orElse(false))
                .blocked(blockedUserRepository.isBlockedEitherWay(viewer.getId(), target.getId()))
                .build();
    }

    @Transactional
    public ProfileMeResponse updateShareCoupons(User user, boolean shareCoupons) {
        User fresh = userRepository.findById(user.getId()).orElseThrow();
        fresh.setShareCoupons(shareCoupons);
        userRepository.save(fresh);
        return getMyProfile(fresh);
    }
}
