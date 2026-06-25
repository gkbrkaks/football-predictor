package com.footballpredictor.config;

import com.footballpredictor.service.MatchResultSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "football.demo-cycle.enabled", havingValue = "false", matchIfMissing = true)
@RequiredArgsConstructor
public class MatchResultSyncScheduler {

    private final MatchResultSyncService matchResultSyncService;

    @Scheduled(fixedRateString = "${football.sync.interval-ms:60000}")
    public void syncResults() {
        matchResultSyncService.syncPendingResults();
    }
}
