package com.footballpredictor.service;

import com.footballpredictor.dto.response.FriendResponse;
import com.footballpredictor.entity.Friendship;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.FriendshipStatus;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.FriendshipRepository;
import com.footballpredictor.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;
    private final GamificationService gamificationService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<FriendResponse> getFriends(User user) {
        List<FriendResponse> result = new ArrayList<>();
        friendshipRepository.findByUserAndStatus(user, FriendshipStatus.ACCEPTED)
                .forEach(f -> result.add(toResponse(f, user)));
        friendshipRepository.findByUserAndStatus(user, FriendshipStatus.PENDING)
                .forEach(f -> result.add(toResponse(f, user)));
        return result;
    }

    @Transactional
    public FriendResponse sendRequest(User requester, Long addresseeId) {
        if (requester.getId().equals(addresseeId)) {
            throw new ApiException("Kendine arkadaşlık isteği gönderemezsin", HttpStatus.BAD_REQUEST);
        }

        User addressee = userRepository.findById(addresseeId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));

        friendshipRepository.findByRequesterAndAddressee(requester, addressee)
                .ifPresent(f -> {
                    throw new ApiException("İstek zaten gönderilmiş", HttpStatus.CONFLICT);
                });

        Friendship friendship = friendshipRepository.save(Friendship.builder()
                .requester(requester)
                .addressee(addressee)
                .status(FriendshipStatus.PENDING)
                .build());

        notificationService.notify(addressee, NotificationType.FRIEND_REQUEST,
                "Yeni arkadaşlık isteği",
                requester.getUsername() + " seni arkadaş olarak eklemek istiyor.",
                "{\"friendshipId\":" + friendship.getId() + "}");

        return toResponse(friendship, requester);
    }

    @Transactional
    public FriendResponse acceptRequest(User user, Long friendshipId) {
        Friendship friendship = friendshipRepository.findById(friendshipId)
                .orElseThrow(() -> new ApiException("İstek bulunamadı", HttpStatus.NOT_FOUND));

        if (!friendship.getAddressee().getId().equals(user.getId())) {
            throw new ApiException("Bu isteği kabul edemezsin", HttpStatus.FORBIDDEN);
        }

        if (friendship.getStatus() != FriendshipStatus.PENDING) {
            throw new ApiException("İstek zaten işlenmiş", HttpStatus.CONFLICT);
        }

        friendship.setStatus(FriendshipStatus.ACCEPTED);
        friendshipRepository.save(friendship);

        long friendCount = friendshipRepository.findByUserAndStatus(user, FriendshipStatus.ACCEPTED).size();
        gamificationService.onFriendAccepted(user, (int) friendCount);
        gamificationService.onFriendAccepted(friendship.getRequester(),
                (int) friendshipRepository.findByUserAndStatus(friendship.getRequester(), FriendshipStatus.ACCEPTED).size());

        notificationService.notify(friendship.getRequester(), NotificationType.FRIEND_REQUEST,
                "Arkadaşlık kabul edildi",
                user.getUsername() + " arkadaşlık isteğini kabul etti.",
                null);

        return toResponse(friendship, user);
    }

    private FriendResponse toResponse(Friendship friendship, User currentUser) {
        boolean incoming = friendship.getAddressee().getId().equals(currentUser.getId());
        User other = incoming ? friendship.getRequester() : friendship.getAddressee();

        return FriendResponse.builder()
                .friendshipId(friendship.getId())
                .userId(other.getId())
                .username(other.getUsername())
                .status(friendship.getStatus())
                .incoming(incoming)
                .createdAt(friendship.getCreatedAt())
                .build();
    }
}
