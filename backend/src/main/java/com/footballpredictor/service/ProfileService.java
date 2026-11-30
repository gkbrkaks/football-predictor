package com.footballpredictor.service;

import com.footballpredictor.dto.response.ProfileMeResponse;
import com.footballpredictor.dto.request.UpdateSearchableRequest;
import com.footballpredictor.dto.response.UserSearchResultResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.FriendRequestStatus;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.BlockedUserRepository;
import com.footballpredictor.repository.FriendRequestRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.repository.UserScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
    private final com.footballpredictor.service.premium.PremiumBadgeService premiumBadgeService;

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
                .shareCoupons(fresh.isShareCoupons())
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
                .build();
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
