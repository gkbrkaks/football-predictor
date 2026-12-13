package com.ninetyduel.config;

import com.ninetyduel.service.MatchResultSyncService;
import com.ninetyduel.service.MatchSyncService;
import com.ninetyduel.service.OddsSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Single place that drives all external data syncs. Intervals are configured per job
 * (football.sync.*) so they can be tuned to the provider's quota.
 */
@Component
@ConditionalOnExpression("${football.demo-cycle.enabled:false} == false and ${football.sync.enabled:true}")
@RequiredArgsConstructor
@Slf4j
public class DataSyncScheduler {

    private final MatchSyncService matchSyncService;
    private final MatchResultSyncService matchResultSyncService;
    private final OddsSyncService oddsSyncService;

    /** Runs off the main thread so a slow/rate-limited provider does not delay startup. */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        log.info("Startup sync: fixtures + odds");
        runSafely("fixtures", matchSyncService::syncUpcomingMatches);
        runSafely("odds", oddsSyncService::syncOddsBatch);
    }

    @Scheduled(initialDelayString = "${football.sync.fixtures-interval-ms:43200000}",
            fixedDelayString = "${football.sync.fixtures-interval-ms:43200000}")
    @SchedulerLock(name = "sync-fixtures")
    public void syncFixtures() {
        runSafely("fixtures", matchSyncService::syncUpcomingMatches);
    }

    @Scheduled(initialDelayString = "${football.sync.odds-interval-ms:10800000}",
            fixedDelayString = "${football.sync.odds-interval-ms:10800000}")
    @SchedulerLock(name = "sync-odds")
    public void syncOdds() {
        runSafely("odds", oddsSyncService::syncOddsBatch);
    }

    @Scheduled(initialDelayString = "60000", fixedDelayString = "${football.sync.results-interval-ms:60000}")
    @SchedulerLock(name = "sync-results", lockAtMostFor = "PT5M")
    public void syncResults() {
        runSafely("results", matchResultSyncService::syncPendingResults);
    }

    /** Live scores; makes no provider call while none of our matches can be in play. */
    @Scheduled(initialDelayString = "30000", fixedDelayString = "${football.sync.live-interval-ms:15000}")
    @SchedulerLock(name = "sync-live", lockAtMostFor = "PT2M")
    public void syncLive() {
        runSafely("live", matchResultSyncService::syncLiveScores);
    }

    private void runSafely(String job, Runnable task) {
        try {
            task.run();
        } catch (Exception e) {
            log.error("Sync job '{}' failed: {}", job, e.getMessage(), e);
        }
    }
}
