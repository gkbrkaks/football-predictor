package com.ninetyduel.service;

import com.ninetyduel.dto.response.UserSearchResultResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.FriendRequestStatus;
import com.ninetyduel.repository.BlockedUserRepository;
import com.ninetyduel.repository.FriendLinkRepository;
import com.ninetyduel.repository.FriendRequestRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserSearchService {

    private final UserRepository userRepository;
    private final FriendLinkRepository friendLinkRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final BlockedUserRepository blockedUserRepository;

    @Transactional(readOnly = true)
    public List<UserSearchResultResponse> search(User viewer, String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String trimmed = query.trim();
        boolean looksLikeCode = trimmed.contains("-") || trimmed.length() <= 20;
        return userRepository.searchUsers(viewer.getId(), trimmed, looksLikeCode, PageRequest.of(0, 30))
                .stream()
                .map(u -> toResult(viewer, u))
                .toList();
    }

    private UserSearchResultResponse toResult(User viewer, User target) {
        boolean friend = friendLinkRepository.areFriends(viewer.getId(), target.getId());
        Optional<com.ninetyduel.entity.FriendRequest> pending =
                friendRequestRepository.findPendingBetween(viewer.getId(), target.getId());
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
}
