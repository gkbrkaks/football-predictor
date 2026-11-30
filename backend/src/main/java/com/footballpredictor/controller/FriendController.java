package com.footballpredictor.controller;

import com.footballpredictor.dto.request.SendFriendRequestRequest;
import com.footballpredictor.dto.request.UserReportRequest;
import com.footballpredictor.dto.response.FriendProfileResponse;
import com.footballpredictor.dto.response.FriendRequestResponse;
import com.footballpredictor.dto.response.FriendResponse;
import com.footballpredictor.dto.response.UserSearchResultResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.BlockService;
import com.footballpredictor.service.FriendService;
import com.footballpredictor.service.UserReportService;
import com.footballpredictor.service.UserSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class FriendController {

    private final com.footballpredictor.service.HeadToHeadService headToHeadService;
    private final com.footballpredictor.service.CouponService couponService;

    private final FriendService friendService;
    private final BlockService blockService;
    private final UserSearchService userSearchService;
    private final UserReportService userReportService;
    private final CurrentUserService currentUserService;

    @GetMapping("/api/friends")
    public List<FriendResponse> getFriends(
            @RequestParam(required = false) String query,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return friendService.getFriends(currentUserService.requireUser(userDetails), query);
    }

    @GetMapping("/api/friends/recent")
    public List<FriendResponse> getRecentFriends(@AuthenticationPrincipal UserDetails userDetails) {
        return friendService.getRecentFriends(currentUserService.requireUser(userDetails), 10);
    }

    @GetMapping("/api/friends/suggestions")
    public List<UserSearchResultResponse> getSuggestions(@AuthenticationPrincipal UserDetails userDetails) {
        return friendService.getFriendSuggestions(currentUserService.requireUser(userDetails), 20);
    }

    /** Premium: a friend's coupons (global league and leagues you share). */
    @GetMapping("/api/friends/{userId}/coupons")
    public List<com.footballpredictor.dto.response.CouponResponse> friendCoupons(
            @AuthenticationPrincipal UserDetails userDetails, @PathVariable Long userId) {
        return couponService.getFriendCoupons(currentUserService.requireUser(userDetails), userId);
    }

    /** Premium: head-to-head comparison with a friend. */
    @GetMapping("/api/friends/{userId}/head-to-head")
    public com.footballpredictor.dto.response.HeadToHeadResponse headToHead(
            @AuthenticationPrincipal UserDetails userDetails, @PathVariable Long userId) {
        return headToHeadService.compare(currentUserService.requireUser(userDetails), userId);
    }

    @GetMapping("/api/friends/{userId}/profile")
    public FriendProfileResponse getFriendProfile(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return friendService.getFriendProfile(currentUserService.requireUser(userDetails), userId);
    }

    @PostMapping("/api/friends/requests")
    public FriendRequestResponse sendRequest(
            @Valid @RequestBody SendFriendRequestRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return friendService.sendRequest(currentUserService.requireUser(userDetails), request);
    }

    @GetMapping("/api/friends/requests/incoming")
    public List<FriendRequestResponse> incoming(@AuthenticationPrincipal UserDetails userDetails) {
        return friendService.getIncomingRequests(currentUserService.requireUser(userDetails));
    }

    @GetMapping("/api/friends/requests/outgoing")
    public List<FriendRequestResponse> outgoing(@AuthenticationPrincipal UserDetails userDetails) {
        return friendService.getOutgoingRequests(currentUserService.requireUser(userDetails));
    }

    @PostMapping("/api/friends/requests/{requestId}/accept")
    public Map<String, String> accept(
            @PathVariable Long requestId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        friendService.acceptRequest(currentUserService.requireUser(userDetails), requestId);
        return Map.of("status", "accepted");
    }

    @PostMapping("/api/friends/requests/{requestId}/reject")
    public Map<String, String> reject(
            @PathVariable Long requestId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        friendService.rejectRequest(currentUserService.requireUser(userDetails), requestId);
        return Map.of("status", "rejected");
    }

    @PostMapping("/api/friends/requests/{requestId}/cancel")
    public Map<String, String> cancel(
            @PathVariable Long requestId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        friendService.cancelRequest(currentUserService.requireUser(userDetails), requestId);
        return Map.of("status", "cancelled");
    }

    @DeleteMapping("/api/friends/{friendUserId}")
    public Map<String, String> removeFriend(
            @PathVariable Long friendUserId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        friendService.removeFriend(currentUserService.requireUser(userDetails), friendUserId);
        return Map.of("status", "removed");
    }

    @PostMapping("/api/users/{userId}/block")
    public Map<String, String> block(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        blockService.blockUser(currentUserService.requireUser(userDetails), userId);
        return Map.of("status", "blocked");
    }

    @DeleteMapping("/api/users/{userId}/block")
    public Map<String, String> unblock(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        blockService.unblockUser(currentUserService.requireUser(userDetails), userId);
        return Map.of("status", "unblocked");
    }

    @GetMapping("/api/users/search")
    public List<UserSearchResultResponse> searchUsers(
            @RequestParam String query,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return userSearchService.search(currentUserService.requireUser(userDetails), query);
    }

    @PostMapping("/api/users/{userId}/report")
    public Map<String, String> reportUser(
            @PathVariable Long userId,
            @Valid @RequestBody UserReportRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        userReportService.reportUser(currentUserService.requireUser(userDetails), userId, request);
        return Map.of("status", "reported");
    }
}
