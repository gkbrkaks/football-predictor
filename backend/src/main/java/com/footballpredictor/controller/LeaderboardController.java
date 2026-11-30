package com.footballpredictor.controller;

import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.dto.response.LeaderboardMeResponse;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/leaderboard")
@RequiredArgsConstructor
public class LeaderboardController {

    private final LeaderboardService leaderboardService;
    private final CurrentUserService currentUserService;
    private final com.footballpredictor.service.FriendService friendService;

    @GetMapping
    public List<LeaderboardEntryResponse> getLeaderboard(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long leagueId,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        // this endpoint is also open without login (no relations then, and no private leagues)
        com.footballpredictor.entity.User viewer = userDetails == null ? null : currentUserService.requireUser(userDetails);
        leaderboardService.assertCanView(viewer, leagueId);
        List<LeaderboardEntryResponse> rows = leaderboardService.getLeaderboard(leagueId, period, periodKey);
        if (viewer != null) {
            // tap on a row: friend -> profile, otherwise add as friend
            friendService.markRelations(viewer, rows);
        }
        return rows;
    }

    @GetMapping("/me")
    public LeaderboardMeResponse getMyRank(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long leagueId,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        return leaderboardService.getMyRank(
                currentUserService.requireUser(userDetails), leagueId, period, periodKey);
    }
}
