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

    @GetMapping
    public List<LeaderboardEntryResponse> getLeaderboard(
            @RequestParam(required = false) Long leagueId,
            @RequestParam(defaultValue = "ALL_TIME") PeriodType period,
            @RequestParam(required = false) String periodKey
    ) {
        return leaderboardService.getLeaderboard(leagueId, period, periodKey);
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
