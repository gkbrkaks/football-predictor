package com.footballpredictor.service;

import com.footballpredictor.entity.BlockedUser;
import com.footballpredictor.entity.User;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.BlockedUserRepository;
import com.footballpredictor.repository.FriendLinkRepository;
import com.footballpredictor.repository.FriendRequestRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.enums.FriendRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class BlockService {

    private final BlockedUserRepository blockedUserRepository;
    private final UserRepository userRepository;
    private final FriendLinkRepository friendLinkRepository;
    private final FriendRequestRepository friendRequestRepository;

    @Transactional
    public void blockUser(User blocker, Long blockedUserId) {
        if (blocker.getId().equals(blockedUserId)) {
            throw new ApiException("Kendini engelleyemezsin", HttpStatus.BAD_REQUEST);
        }
        User blocked = userRepository.findById(blockedUserId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (blockedUserRepository.existsByBlockerAndBlocked(blocker, blocked)) {
            return;
        }
        blockedUserRepository.save(BlockedUser.builder()
                .blocker(blocker)
                .blocked(blocked)
                .build());

        removeFriendshipIfExists(blocker.getId(), blockedUserId);
        cancelPendingRequestsBetween(blocker.getId(), blockedUserId);
    }

    @Transactional
    public void unblockUser(User blocker, Long blockedUserId) {
        User blocked = userRepository.findById(blockedUserId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        blockedUserRepository.findByBlockerAndBlocked(blocker, blocked)
                .ifPresent(blockedUserRepository::delete);
    }

    private void removeFriendshipIfExists(Long userIdA, Long userIdB) {
        long[] pair = com.footballpredictor.entity.FriendLink.canonicalPair(userIdA, userIdB);
        friendLinkRepository.findByUserLowIdAndUserHighId(pair[0], pair[1])
                .ifPresent(friendLinkRepository::delete);
    }

    private void cancelPendingRequestsBetween(Long userIdA, Long userIdB) {
        friendRequestRepository.findPendingBetween(userIdA, userIdB).ifPresent(request -> {
            request.setStatus(FriendRequestStatus.CANCELLED);
            request.setCancelledAt(Instant.now());
            friendRequestRepository.save(request);
        });
    }
}
