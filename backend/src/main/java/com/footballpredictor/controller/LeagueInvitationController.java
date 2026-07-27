package com.footballpredictor.controller;

import com.footballpredictor.dto.request.LeagueInvitationBatchRequest;
import com.footballpredictor.dto.response.LeagueInvitationResponse;
import com.footballpredictor.dto.response.UserSearchResultResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.ProfileService;
import com.footballpredictor.service.LeagueInvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class LeagueInvitationController {

    private final LeagueInvitationService leagueInvitationService;
    private final ProfileService profileService;
    private final CurrentUserService currentUserService;

    @PostMapping("/api/leagues/{leagueId}/invitations")
    public List<LeagueInvitationResponse> sendInvitations(
            @PathVariable Long leagueId,
            @Valid @RequestBody LeagueInvitationBatchRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueInvitationService.sendInvitations(
                currentUserService.requireUser(userDetails), leagueId, request);
    }

    @GetMapping("/api/leagues/invitations/incoming")
    public List<LeagueInvitationResponse> incoming(@AuthenticationPrincipal UserDetails userDetails) {
        return leagueInvitationService.getIncomingInvitations(currentUserService.requireUser(userDetails));
    }

    @PostMapping("/api/leagues/invitations/{invitationId}/accept")
    public LeagueInvitationResponse accept(
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueInvitationService.acceptInvitation(
                currentUserService.requireUser(userDetails), invitationId);
    }

    @PostMapping("/api/leagues/invitations/{invitationId}/reject")
    public Map<String, String> reject(
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        leagueInvitationService.rejectInvitation(currentUserService.requireUser(userDetails), invitationId);
        return Map.of("status", "rejected");
    }

    @PostMapping("/api/leagues/invitations/{invitationId}/cancel")
    public Map<String, String> cancel(
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        leagueInvitationService.cancelInvitation(currentUserService.requireUser(userDetails), invitationId);
        return Map.of("status", "cancelled");
    }

    @GetMapping("/api/users/code/{publicUserCode}")
    public UserSearchResultResponse getByCode(
            @PathVariable String publicUserCode,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return profileService.getByPublicCode(currentUserService.requireUser(userDetails), publicUserCode);
    }
}
