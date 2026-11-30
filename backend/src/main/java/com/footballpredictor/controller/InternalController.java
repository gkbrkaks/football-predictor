package com.footballpredictor.controller;

import com.footballpredictor.service.MatchResultSyncService;
import com.footballpredictor.service.MatchSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalController {

    private final MatchSyncService matchSyncService;
    private final MatchResultSyncService matchResultSyncService;
    private final com.footballpredictor.service.MatchRetentionService matchRetentionService;
    private final com.footballpredictor.service.OddsSyncService oddsSyncService;
    private final com.footballpredictor.service.CreditBonusService creditBonusService;

    /** Runs the daily cleanup now (old/unused matches, odds of started matches). */
    @PostMapping("/maintenance/cleanup")
    public Map<String, Object> cleanup() {
        var result = matchRetentionService.cleanup();
        return Map.of("oddsRowsDeleted", result.oddsRowsDeleted(), "matchesDeleted", result.matchesDeleted());
    }

    /** Refreshes due odds now instead of waiting for the scheduler. */
    @PostMapping("/odds/sync")
    public Map<String, Object> syncOdds() {
        return Map.of("saved", oddsSyncService.syncOddsBatch());
    }

    @PostMapping("/matches/sync")
    public Map<String, Object> syncMatches() {
        int count = matchSyncService.syncUpcomingMatches();
        return Map.of("synced", count);
    }

    @PostMapping("/results/sync")
    public Map<String, Object> syncResults() {
        int count = matchResultSyncService.syncPendingResults();
        return Map.of("synced", count);
    }

    @PostMapping("/matches/{externalId}/finish")
    public Map<String, String> finishMatch(@PathVariable String externalId) {
        matchSyncService.syncMatchResult(externalId);
        return Map.of("status", "ok", "externalId", externalId);
    }

    /** Runs this week's Monday credit now (idempotent: wallets already credited this week are skipped). */
    @PostMapping("/credits/weekly")
    public Map<String, Object> weeklyCredits() {
        return Map.of("granted", creditBonusService.grantWeeklyCredits());
    }
}
