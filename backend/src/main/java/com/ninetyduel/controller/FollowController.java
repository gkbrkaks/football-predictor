package com.ninetyduel.controller;

import com.ninetyduel.dto.response.FollowedUserResponse;
import com.ninetyduel.dto.response.PublicStatsResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.BlockedUserRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.FollowService;
import com.ninetyduel.service.ProfileStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Premium follows (up to 5 players, push on their coupons) and public profile statistics. */
@RestController
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;
    private final ProfileStatsService profileStatsService;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final BlockedUserRepository blockedUserRepository;

    @GetMapping("/api/follows")
    public List<FollowedUserResponse> list(@AuthenticationPrincipal UserDetails userDetails) {
        return followService.list(currentUserService.requireUser(userDetails));
    }

    @PostMapping("/api/users/{userId}/follow")
    public List<FollowedUserResponse> follow(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long userId) {
        return followService.follow(currentUserService.requireUser(userDetails), userId);
    }

    @DeleteMapping("/api/users/{userId}/follow")
    public List<FollowedUserResponse> unfollow(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long userId) {
        return followService.unfollow(currentUserService.requireUser(userDetails), userId);
    }

    /** Coupon statistics of any player (also your own): last 30 days and all time. */
    @GetMapping("/api/users/{userId}/public-stats")
    public PublicStatsResponse publicStats(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long userId) {
        User viewer = currentUserService.requireUser(userDetails);
        User target = userRepository.findById(userId)
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (!viewer.getId().equals(target.getId())
                && blockedUserRepository.isBlockedEitherWay(viewer.getId(), target.getId())) {
            throw new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND);
        }
        return profileStatsService.stats(target.getId());
    }
}
