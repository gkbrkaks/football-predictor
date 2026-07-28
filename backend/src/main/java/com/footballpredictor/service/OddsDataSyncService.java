package com.footballpredictor.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@Slf4j
public class OddsDataSyncService {

    private final MatchSyncService matchSyncService;
    private final MatchResultSyncService matchResultSyncService;
    private final OddsSyncService oddsSyncService;

    private int cycle = 0;

    public void runStartupSync() {
        log.info("Running startup odds-api sync (events + odds batches)");
        matchSyncService.syncUpcomingMatches();
        for (int i = 0; i < 5; i++) {
            oddsSyncService.syncOddsBatch();
        }
    }

    /** Every cycle fetches odds; events/results run less often. */
    public void runScheduledSync() {
        log.info("Scheduled sync: fetching odds batch");
        oddsSyncService.syncOddsBatch();

        if (cycle % 5 == 0) {
            log.info("Scheduled sync: fetching events");
            matchSyncService.syncUpcomingMatches();
        }
        if (cycle % 5 == 2) {
            log.info("Scheduled sync: fetching settled results");
            matchResultSyncService.syncPendingResults();
        }
        cycle++;
    }
}
