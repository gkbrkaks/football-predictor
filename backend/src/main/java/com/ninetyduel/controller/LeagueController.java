package com.ninetyduel.controller;

import com.ninetyduel.dto.request.CreateLeagueRequest;
import com.ninetyduel.dto.request.JoinLeagueRequest;
import com.ninetyduel.dto.response.LeagueMemberResponse;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.LeagueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leagues")
@RequiredArgsConstructor
public class LeagueController {

    private final LeagueService leagueService;
    private final com.ninetyduel.service.LeagueDepartureService leagueDepartureService;
    private final CurrentUserService currentUserService;

    @GetMapping
    public List<LeagueResponse> myLeagues(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return leagueService.getMyLeagues(user);
    }

    @GetMapping("/public")
    public List<LeagueResponse> publicLeagues(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return leagueService.getPublicLeagues(user);
    }

    @GetMapping("/{id}")
    public LeagueResponse getLeague(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.getLeague(id, currentUserService.requireUser(userDetails));
    }

    @GetMapping("/{id}/members")
    public List<LeagueMemberResponse> getMembers(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.getMembers(id, currentUserService.requireUser(userDetails));
    }

    @PostMapping
    public LeagueResponse create(
            @Valid @RequestBody CreateLeagueRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.createLeague(currentUserService.requireUser(userDetails), request);
    }

    @PostMapping("/join")
    public LeagueResponse join(
            @Valid @RequestBody JoinLeagueRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.joinLeague(currentUserService.requireUser(userDetails), request);
    }

    @PostMapping("/{id}/join")
    public LeagueResponse joinPublic(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.joinPublicLeague(currentUserService.requireUser(userDetails), id);
    }

    /** Leave a private or public league (not the owner). Credits and coupons are kept for a rejoin. */
    @PostMapping("/{id}/leave")
    public org.springframework.http.ResponseEntity<Void> leave(
            @PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        leagueDepartureService.leave(currentUserService.requireUser(userDetails), id);
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    /** League owner removes a member; the member cannot join this league again. */
    @DeleteMapping("/{id}/members/{userId}")
    public org.springframework.http.ResponseEntity<Void> removeMember(
            @PathVariable Long id, @PathVariable Long userId, @AuthenticationPrincipal UserDetails userDetails) {
        leagueDepartureService.removeMember(currentUserService.requireUser(userDetails), id, userId);
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    /** Free plan over the limit: keep this league active (others of its type become read-only). */
    @PostMapping("/{id}/activate")
    public LeagueResponse activate(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return leagueService.activateLeague(currentUserService.requireUser(userDetails), id);
    }

    @PostMapping("/private/create")
    public LeagueResponse createPrivate(
            @Valid @RequestBody CreateLeagueRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.createPrivateLeague(currentUserService.requireUser(userDetails), request);
    }

    @PostMapping("/private/join")
    public LeagueResponse joinPrivate(
            @Valid @RequestBody JoinLeagueRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return leagueService.joinPrivateLeague(currentUserService.requireUser(userDetails), request);
    }

    @GetMapping("/private/my")
    public LeagueResponse myPrivateLeague(@AuthenticationPrincipal UserDetails userDetails) {
        return leagueService.getMyPrivateLeague(currentUserService.requireUser(userDetails));
    }
}
