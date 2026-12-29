package com.ninetyduel.service;

import com.ninetyduel.dto.response.FollowedUserResponse;
import com.ninetyduel.entity.Coupon;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserFollow;
import com.ninetyduel.enums.CouponContext;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.BlockedUserRepository;
import com.ninetyduel.repository.CouponRepository;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.UserFollowRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.premium.PremiumBadgeService;
import com.ninetyduel.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Premium: follow up to {@link #MAX_FOLLOWS} players and get a push when they submit a coupon the follower can
 * see (global league, or a league both are in). The followed player only sees how many followers they have.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FollowService {

    public static final int MAX_FOLLOWS = 5;
    public static final String FOLLOW_LIMIT = "FOLLOW_LIMIT";
    /** A burst of coupons from the same player sends one push per follower in this window. */
    static final Duration NOTIFY_COOLDOWN = Duration.ofMinutes(30);

    private final UserFollowRepository followRepository;
    private final UserRepository userRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final CouponRepository couponRepository;
    private final PremiumService premiumService;
    private final PremiumBadgeService premiumBadgeService;
    private final NotificationService notificationService;
    private final Clock clock;

    private static String jsonEscape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Transactional
    public List<FollowedUserResponse> follow(User viewer, Long targetId) {
        if (!premiumService.isPremium(viewer)) {
            throw new ApiException("Oyuncu takip etmek Premium özelliğidir",
                    HttpStatus.FORBIDDEN, PremiumService.PREMIUM_REQUIRED);
        }
        if (viewer.getId().equals(targetId)) {
            throw new ApiException("Kendini takip edemezsin", HttpStatus.BAD_REQUEST);
        }
        User target = userRepository.findById(targetId)
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (blockedUserRepository.isBlockedEitherWay(viewer.getId(), target.getId())) {
            throw new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND);
        }
        if (!followRepository.existsByFollowerIdAndFollowedId(viewer.getId(), target.getId())) {
            if (followRepository.countByFollowerId(viewer.getId()) >= MAX_FOLLOWS) {
                throw new ApiException("En fazla " + MAX_FOLLOWS + " oyuncu takip edebilirsin. Yeni birini takip etmek için birini takipten çıkar.",
                        HttpStatus.CONFLICT, FOLLOW_LIMIT);
            }
            followRepository.save(UserFollow.builder().follower(viewer).followed(target).build());
        }
        return list(viewer);
    }

    @Transactional
    public List<FollowedUserResponse> unfollow(User viewer, Long targetId) {
        followRepository.findByFollowerIdAndFollowedId(viewer.getId(), targetId).ifPresent(followRepository::delete);
        return list(viewer);
    }

    @Transactional(readOnly = true)
    public List<FollowedUserResponse> list(User viewer) {
        List<FollowedUserResponse> list = followRepository.findByFollowerId(viewer.getId()).stream()
                .filter(f -> f.getFollowed().getDeletedAt() == null)
                .map(f -> FollowedUserResponse.builder()
                        .userId(f.getFollowed().getId())
                        .username(f.getFollowed().getUsername())
                        .avatarUrl(f.getFollowed().getAvatarUrl())
                        .followedAt(f.getCreatedAt())
                        .build())
                .toList();
        premiumBadgeService.mark(list, FollowedUserResponse::getUserId, FollowedUserResponse::setPremium);
        return list;
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(User viewer, Long targetId) {
        return followRepository.existsByFollowerIdAndFollowedId(viewer.getId(), targetId);
    }

    @Transactional(readOnly = true)
    public long followerCount(Long userId) {
        return followRepository.countByFollowedId(userId);
    }

    /** Blocking either way ends follows between the two players. */
    @Transactional
    public void removeBetween(Long a, Long b) {
        followRepository.deleteBetween(a, b);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onCouponSubmitted(CouponSubmittedEvent event) {
        try {
            notifyFollowers(event.couponId());
        } catch (Exception e) {
            log.warn("Follower notification failed for coupon {}: {}", event.couponId(), e.getMessage());
        }
    }

    /** Sends the pushes; returns how many followers were notified. */
    @Transactional
    public int notifyFollowers(Long couponId) {
        Coupon coupon = couponRepository.findById(couponId).orElse(null);
        if (coupon == null) {
            return 0;
        }
        User author = coupon.getUser();
        Instant now = Instant.now(clock);
        int sent = 0;
        for (UserFollow f : followRepository.findByFollowedId(author.getId())) {
            User follower = f.getFollower();
            if (follower.getDeletedAt() != null || !premiumService.isPremium(follower)) {
                continue; // premium ended: the follow is kept, pushes pause until it is renewed
            }
            if (f.getLastNotifiedAt() != null && f.getLastNotifiedAt().isAfter(now.minus(NOTIFY_COOLDOWN))) {
                continue;
            }
            if (coupon.getContext() != CouponContext.GLOBAL && (coupon.getLeague() == null
                    || leagueMemberRepository.findByLeagueAndUser(coupon.getLeague(), follower).isEmpty())) {
                continue; // a league coupon the follower cannot see
            }
            if (blockedUserRepository.isBlockedEitherWay(follower.getId(), author.getId())) {
                continue;
            }
            f.setLastNotifiedAt(now);
            followRepository.save(f);
            notificationService.notify(follower, NotificationType.FOLLOWED_COUPON,
                    author.getUsername() + " yeni bir kupon yaptı",
                    coupon.getSelectionsCount() + " maçlık kuponunu görmek için dokun.",
                    "{\"userId\":" + author.getId() + ",\"couponId\":" + coupon.getId()
                            + ",\"username\":\"" + jsonEscape(author.getUsername()) + "\"}");
            sent++;
        }
        return sent;
    }
}
