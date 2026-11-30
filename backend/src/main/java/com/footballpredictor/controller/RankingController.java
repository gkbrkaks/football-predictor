package com.footballpredictor.controller;

import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.dto.response.LeaderboardMeResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.GlobalLeagueService;
import com.footballpredictor.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rankings")
@RequiredArgsConstructor
public class RankingController {

    private final LeaderboardService leaderboardService;
    private final GlobalLeagueService globalLeagueService;
    private final CurrentUserService currentUserService;
    private final com.footballpredictor.service.FriendService friendService;

    /** Rows with the viewer's relation (tap: friend -> profile, else add as friend); private leagues: members only. */
    private List<LeaderboardEntryResponse> rows(UserDetails userDetails, Long leagueId, PeriodType period, String periodKey) {
        User viewer = currentUserService.requireUser(userDetails);
        leaderboardService.assertCanView(viewer, leagueId);
        List<LeaderboardEntryResponse> rows = leaderboardService.getLeaderboard(leagueId, period, periodKey);
        friendService.markRelations(viewer, rows);
        return rows;
    }

    @GetMapping("/global")
    public List<LeaderboardEntryResponse> global(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        Long leagueId = globalLeagueService.getGlobalLeague().getId();
        return rows(userDetails, leagueId, period, periodKey);
    }

    @GetMapping("/global/me")
    public LeaderboardMeResponse globalMe(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        User user = currentUserService.requireUser(userDetails);
        Long leagueId = globalLeagueService.getGlobalLeague().getId();
        return leaderboardService.getMyRank(user, leagueId, period, periodKey);
    }

    @GetMapping("/private/{leagueId}")
    public List<LeaderboardEntryResponse> privateLeague(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        return rows(userDetails, leagueId, period, periodKey);
    }

    @GetMapping("/private/{leagueId}/me")
    public LeaderboardMeResponse privateMe(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        User user = currentUserService.requireUser(userDetails);
        return leaderboardService.getMyRank(user, leagueId, period, periodKey);
    }

    @GetMapping("/public/{leagueId}")
    public List<LeaderboardEntryResponse> publicLeague(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        return rows(userDetails, leagueId, period, periodKey);
    }

    @GetMapping("/public/{leagueId}/me")
    public LeaderboardMeResponse publicMe(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        User user = currentUserService.requireUser(userDetails);
        return leaderboardService.getMyRank(user, leagueId, period, periodKey);
    }
}
