package com.footballpredictor.controller;

import com.footballpredictor.dto.request.FriendRequestDto;
import com.footballpredictor.dto.response.FriendResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.FriendshipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/friends")
@RequiredArgsConstructor
public class FriendshipController {

    private final FriendshipService friendshipService;
    private final CurrentUserService currentUserService;

    @GetMapping
    public List<FriendResponse> getFriends(@AuthenticationPrincipal UserDetails userDetails) {
        return friendshipService.getFriends(currentUserService.requireUser(userDetails));
    }

    @PostMapping("/request")
    public FriendResponse sendRequest(
            @Valid @RequestBody FriendRequestDto request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return friendshipService.sendRequest(currentUserService.requireUser(userDetails), request.getUserId());
    }

    @PostMapping("/{id}/accept")
    public FriendResponse accept(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return friendshipService.acceptRequest(currentUserService.requireUser(userDetails), id);
    }
}
