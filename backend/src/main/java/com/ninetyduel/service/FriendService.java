package com.ninetyduel.service;

import com.ninetyduel.dto.request.SendFriendRequestRequest;
import com.ninetyduel.dto.response.FriendProfileResponse;
import com.ninetyduel.dto.response.FriendRequestResponse;
import com.ninetyduel.dto.response.FriendResponse;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.dto.response.UserSearchResultResponse;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.FriendRequestStatus;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FriendService {

    private final ProfileStatsService profileStatsService;
    private final FollowService followService;
    private final FriendRequestRepository friendRequestRepository;
    private final FriendLinkRepository friendLinkRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final UserRepository userRepository;
    private final UserScoreRepository userScoreRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final NotificationService notificationService;
    private final com.ninetyduel.service.premium.PremiumBadgeService premiumBadgeService;

    @Transactional
    public FriendRequestResponse sendRequest(User sender, SendFriendRequestRequest request) {
        User receiver = resolveTargetUser(request);
        validateCanSendRequest(sender, receiver);

        FriendRequest friendRequest = friendRequestRepository.save(FriendRequest.builder()
                .sender(sender)
                .receiver(receiver)
                .status(FriendRequestStatus.PENDING)
                .build());

        notificationService.notify(
                receiver,
                NotificationType.FRIEND_REQUEST,
                sender.getUsername() + " arkadaşlık isteği gönderdi",
                (sender.getDisplayName() != null ? sender.getDisplayName() : sender.getUsername())
                        + " seninle arkadaş olmak istiyor.",
                "{\"friendRequestId\":" + friendRequest.getId() + ",\"senderId\":" + sender.getId() + "}",
                friendRequest.getId());

        return toRequestResponse(friendRequest, receiver);
    }

    @Transactional(readOnly = true)
    public List<FriendRequestResponse> getIncomingRequests(User user) {
        return friendRequestRepository.findByReceiverAndStatusOrderByCreatedAtDesc(user, FriendRequestStatus.PENDING)
                .stream()
                .map(fr -> toRequestResponse(fr, fr.getSender()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FriendRequestResponse> getOutgoingRequests(User user) {
        return friendRequestRepository.findBySenderAndStatusOrderByCreatedAtDesc(user, FriendRequestStatus.PENDING)
                .stream()
                .map(fr -> toRequestResponse(fr, fr.getReceiver()))
                .toList();
    }

    @Transactional
    public void acceptRequest(User user, Long requestId) {
        FriendRequest request = getPendingRequestForReceiver(user, requestId);
        request.setStatus(FriendRequestStatus.ACCEPTED);
        request.setRespondedAt(Instant.now());
        friendRequestRepository.save(request);

        long[] pair = FriendLink.canonicalPair(request.getSender().getId(), request.getReceiver().getId());
        if (friendLinkRepository.findByUserLowIdAndUserHighId(pair[0], pair[1]).isEmpty()) {
            friendLinkRepository.save(FriendLink.builder()
                    .userLowId(pair[0])
                    .userHighId(pair[1])
                    .build());
        }

        notificationService.notify(
                request.getSender(),
                NotificationType.FRIEND_ACCEPTED,
                user.getUsername() + " arkadaşlık isteğini kabul etti",
                "Artık " + (user.getDisplayName() != null ? user.getDisplayName() : user.getUsername())
                        + " ile arkadaşsınız.",
                "{\"friendUserId\":" + user.getId() + "}",
                request.getId());
    }

    @Transactional
    public void rejectRequest(User user, Long requestId) {
        FriendRequest request = getPendingRequestForReceiver(user, requestId);
        request.setStatus(FriendRequestStatus.REJECTED);
        request.setRespondedAt(Instant.now());
        friendRequestRepository.save(request);
    }

    @Transactional
    public void cancelRequest(User user, Long requestId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException("İstek bulunamadı", HttpStatus.NOT_FOUND));
        if (!request.getSender().getId().equals(user.getId())) {
            throw new ApiException("Bu isteği iptal edemezsin", HttpStatus.FORBIDDEN);
        }
        if (request.getStatus() != FriendRequestStatus.PENDING) {
            throw new ApiException("İstek zaten işlenmiş", HttpStatus.CONFLICT);
        }
        request.setStatus(FriendRequestStatus.CANCELLED);
        request.setCancelledAt(Instant.now());
        friendRequestRepository.save(request);
    }

    @Transactional(readOnly = true)
    public List<FriendResponse> getFriends(User user, String query) {
        List<FriendLink> links = friendLinkRepository.findAllByUserId(user.getId());
        List<FriendResponse> friends = links.stream()
                .map(link -> otherUser(link, user.getId()))
                .filter(other -> matchesQuery(other, query))
                .map(other -> toFriendResponse(other, linkCreatedAt(links, user.getId(), other.getId())))
                .sorted(Comparator.comparing(FriendResponse::getUsername, String.CASE_INSENSITIVE_ORDER))
                .toList();
        premiumBadgeService.mark(friends, FriendResponse::getUserId, FriendResponse::setPremium);
        return friends;
    }

    @Transactional(readOnly = true)
    public List<FriendResponse> getRecentFriends(User user, int limit) {
        List<FriendResponse> recent = friendLinkRepository.findAllByUserId(user.getId()).stream()
                .limit(limit)
                .map(link -> toFriendResponse(otherUser(link, user.getId()), link.getCreatedAt()))
                .toList();
        premiumBadgeService.mark(recent, FriendResponse::getUserId, FriendResponse::setPremium);
        return recent;
    }

    @Transactional
    public void removeFriend(User user, Long friendUserId) {
        long[] pair = FriendLink.canonicalPair(user.getId(), friendUserId);
        FriendLink link = friendLinkRepository.findByUserLowIdAndUserHighId(pair[0], pair[1])
                .orElseThrow(() -> new ApiException("Arkadaş bulunamadı", HttpStatus.NOT_FOUND));
        friendLinkRepository.delete(link);
    }

    @Transactional(readOnly = true)
    public FriendProfileResponse getFriendProfile(User viewer, Long targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));

        boolean friend = friendLinkRepository.areFriends(viewer.getId(), target.getId());
        boolean blocked = blockedUserRepository.isBlockedEitherWay(viewer.getId(), target.getId());
        Optional<FriendRequest> pending = friendRequestRepository.findPendingBetween(viewer.getId(), target.getId());

        Integer rank = userScoreRepository
                .findGlobalAllTimeByUserId(target.getId(), target.getLeague().getId())
                .map(userScoreRepository::liveRank)
                .orElse(null);
        int totalPoints = userScoreRepository
                .findGlobalAllTimeByUserId(target.getId(), target.getLeague().getId())
                .map(UserScore::getTotalPoints)
                .orElse(0);

        Instant friendsSince = null;
        if (friend) {
            long[] pair = FriendLink.canonicalPair(viewer.getId(), target.getId());
            friendsSince = friendLinkRepository.findByUserLowIdAndUserHighId(pair[0], pair[1])
                    .map(FriendLink::getCreatedAt)
                    .orElse(null);
        }

        List<LeagueResponse> sharedLeagues = getSharedLeagues(viewer, target);

        return FriendProfileResponse.builder()
                .id(target.getId())
                .username(target.getUsername())
                .displayName(target.getDisplayName())
                .avatarUrl(target.getAvatarUrl())
                .publicUserCode(target.getPublicUserCode())
                .globalRank(rank)
                .totalPoints(totalPoints)
                .friendCount((int) friendLinkRepository.countByUserId(target.getId()))
                .friend(friend)
                .pendingOutgoing(pending.map(p -> p.getSender().getId().equals(viewer.getId())).orElse(false))
                .pendingIncoming(pending.map(p -> p.getReceiver().getId().equals(viewer.getId())).orElse(false))
                .blocked(blocked)
                .sharedLeagues(sharedLeagues)
                .friendsSince(friendsSince)
                .couponsShared(true)
                .level(target.getLevel())
                .stats(blocked ? null : profileStatsService.stats(target.getId()))
                .followerCount(followService.followerCount(target.getId()))
                .following(followService.isFollowing(viewer, target.getId()))
                .premium(premiumBadgeService.isPremium(target.getId()))
                .build();
    }

    @Transactional(readOnly = true)
    public List<UserSearchResultResponse> getFriendSuggestions(User user, int limit) {
        Set<Long> friendIds = friendLinkRepository.findAllByUserId(user.getId()).stream()
                .map(link -> otherUserId(link, user.getId()))
                .collect(Collectors.toSet());
        friendIds.add(user.getId());

        Set<Long> candidateIds = new LinkedHashSet<>();
        for (Long friendId : friendIds) {
            if (friendId.equals(user.getId())) continue;
            friendLinkRepository.findAllByUserId(friendId).stream()
                    .map(link -> otherUserId(link, friendId))
                    .filter(id -> !friendIds.contains(id))
                    .forEach(candidateIds::add);
        }

        return candidateIds.stream()
                .limit(limit)
                .map(id -> userRepository.findById(id).orElse(null))
                .filter(Objects::nonNull)
                .map(u -> buildSearchResult(user, u))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countFriends(Long userId) {
        return friendLinkRepository.countByUserId(userId);
    }

    @Transactional(readOnly = true)
    public long countIncomingPending(User user) {
        return friendRequestRepository.countByReceiverAndStatus(user, FriendRequestStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public boolean areFriends(Long userIdA, Long userIdB) {
        return friendLinkRepository.areFriends(userIdA, userIdB);
    }

    private User resolveTargetUser(SendFriendRequestRequest request) {
        if (request.getUserId() != null) {
            return userRepository.findById(request.getUserId())
                    .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        }
        if (request.getPublicUserCode() != null && !request.getPublicUserCode().isBlank()) {
            return userRepository.findByPublicUserCode(request.getPublicUserCode().trim().toUpperCase())
                    .orElseThrow(() -> new ApiException("Kullanıcı kodu bulunamadı", HttpStatus.NOT_FOUND));
        }
        throw new ApiException("userId veya publicUserCode gerekli", HttpStatus.BAD_REQUEST);
    }

    private void validateCanSendRequest(User sender, User receiver) {
        if (sender.getId().equals(receiver.getId())) {
            throw new ApiException("Kendine arkadaşlık isteği gönderemezsin", HttpStatus.BAD_REQUEST);
        }
        if (blockedUserRepository.isBlockedEitherWay(sender.getId(), receiver.getId())) {
            throw new ApiException("Bu kullanıcıya istek gönderemezsin", HttpStatus.FORBIDDEN);
        }
        if (friendLinkRepository.areFriends(sender.getId(), receiver.getId())) {
            throw new ApiException("Zaten arkadaşsınız", HttpStatus.CONFLICT);
        }
        if (friendRequestRepository.findPendingBetween(sender.getId(), receiver.getId()).isPresent()) {
            throw new ApiException("Bekleyen arkadaşlık isteği zaten var", HttpStatus.CONFLICT);
        }
    }

    private FriendRequest getPendingRequestForReceiver(User user, Long requestId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException("İstek bulunamadı", HttpStatus.NOT_FOUND));
        if (!request.getReceiver().getId().equals(user.getId())) {
            throw new ApiException("Bu isteği yanıtlayamazsın", HttpStatus.FORBIDDEN);
        }
        if (request.getStatus() != FriendRequestStatus.PENDING) {
            throw new ApiException("İstek zaten işlenmiş", HttpStatus.CONFLICT);
        }
        return request;
    }

    private User otherUser(FriendLink link, Long userId) {
        return link.getUserLowId().equals(userId)
                ? link.getUserHigh() != null ? link.getUserHigh() : userRepository.findById(link.getUserHighId()).orElseThrow()
                : link.getUserLow() != null ? link.getUserLow() : userRepository.findById(link.getUserLowId()).orElseThrow();
    }

    private long otherUserId(FriendLink link, Long userId) {
        return link.getUserLowId().equals(userId) ? link.getUserHighId() : link.getUserLowId();
    }

    private Instant linkCreatedAt(List<FriendLink> links, Long userId, Long otherId) {
        long[] pair = FriendLink.canonicalPair(userId, otherId);
        return links.stream()
                .filter(l -> l.getUserLowId() == pair[0] && l.getUserHighId() == pair[1])
                .map(FriendLink::getCreatedAt)
                .findFirst()
                .orElse(null);
    }

    private boolean matchesQuery(User user, String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.trim().toLowerCase();
        return user.getUsername().toLowerCase().contains(q)
                || (user.getDisplayName() != null && user.getDisplayName().toLowerCase().contains(q))
                || (user.getPublicUserCode() != null && user.getPublicUserCode().toLowerCase().contains(q));
    }

    private FriendResponse toFriendResponse(User user, Instant friendsSince) {
        return FriendResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .avatarUrl(user.getAvatarUrl())
                .publicUserCode(user.getPublicUserCode())
                .friendsSince(friendsSince)
                .build();
    }

    private FriendRequestResponse toRequestResponse(FriendRequest request, User other) {
        return FriendRequestResponse.builder()
                .id(request.getId())
                .userId(other.getId())
                .username(other.getUsername())
                .displayName(other.getDisplayName())
                .avatarUrl(other.getAvatarUrl())
                .publicUserCode(other.getPublicUserCode())
                .status(request.getStatus())
                .createdAt(request.getCreatedAt())
                .respondedAt(request.getRespondedAt())
                .build();
    }

    private List<LeagueResponse> getSharedLeagues(User viewer, User target) {
        Set<Long> viewerLeagueIds = leagueMemberRepository.findByUser(viewer).stream()
                .map(m -> m.getLeague().getId())
                .collect(Collectors.toSet());
        return leagueMemberRepository.findByUser(target).stream()
                .filter(m -> viewerLeagueIds.contains(m.getLeague().getId()))
                .map(m -> toLeagueSummary(m.getLeague(), viewer))
                .toList();
    }

    private LeagueResponse toLeagueSummary(League league, User viewer) {
        LeagueMemberRole myRole = leagueMemberRepository.findByLeagueAndUser(league, viewer)
                .map(LeagueMember::getRole)
                .orElse(null);
        return LeagueResponse.builder()
                .id(league.getId())
                .name(league.getName())
                .description(league.getDescription())
                .leagueType(league.getLeagueType())
                .memberCount((int) leagueMemberRepository.countByLeague(league))
                .maxMembers(league.getMaxMembers())
                .myRole(myRole)
                .createdAt(league.getCreatedAt())
                .build();
    }

    private UserSearchResultResponse buildSearchResult(User viewer, User target) {
        boolean friend = friendLinkRepository.areFriends(viewer.getId(), target.getId());
        Optional<FriendRequest> pending = friendRequestRepository.findPendingBetween(viewer.getId(), target.getId());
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

    /** Marks each leaderboard row with its relation to the viewer (one query per kind, not per row). */
    @Transactional(readOnly = true)
    public void markRelations(User viewer, java.util.List<com.ninetyduel.dto.response.LeaderboardEntryResponse> rows) {
        if (rows.isEmpty()) {
            return;
        }
        java.util.Set<Long> friends = friendLinkRepository.findAllByUserId(viewer.getId()).stream()
                .map(link -> otherUserId(link, viewer.getId()))
                .collect(Collectors.toSet());
        java.util.Set<Long> outgoing = friendRequestRepository
                .findBySenderAndStatusOrderByCreatedAtDesc(viewer, FriendRequestStatus.PENDING).stream()
                .map(r -> r.getReceiver().getId()).collect(Collectors.toSet());
        java.util.Map<Long, Long> incoming = new java.util.HashMap<>();
        friendRequestRepository.findByReceiverAndStatusOrderByCreatedAtDesc(viewer, FriendRequestStatus.PENDING)
                .forEach(r -> incoming.putIfAbsent(r.getSender().getId(), r.getId()));
        java.util.Set<Long> blocked = new java.util.HashSet<>(blockedUserRepository.findBlockRelatedUserIds(viewer.getId()));
        java.util.Set<Long> deleted = userRepository.findAllById(rows.stream()
                        .map(com.ninetyduel.dto.response.LeaderboardEntryResponse::getUserId).toList()).stream()
                .filter(u -> u.getDeletedAt() != null).map(User::getId).collect(Collectors.toSet());

        for (var row : rows) {
            Long id = row.getUserId();
            String relation;
            if (id.equals(viewer.getId())) relation = "SELF";
            else if (deleted.contains(id) || blocked.contains(id)) relation = "UNAVAILABLE";
            else if (friends.contains(id)) relation = "FRIEND";
            else if (incoming.containsKey(id)) relation = "INCOMING";
            else if (outgoing.contains(id)) relation = "OUTGOING";
            else relation = "NONE";
            row.setRelation(relation);
            row.setFriendRequestId("INCOMING".equals(relation) ? incoming.get(id) : null);
        }
    }
}
