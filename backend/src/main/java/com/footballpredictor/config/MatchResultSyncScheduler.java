package com.footballpredictor.config;

import com.footballpredictor.service.MatchResultSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

@Component
@ConditionalOnProperty(name = "football.demo-cycle.enabled", havingValue = "false", matchIfMissing = true)
@ConditionalOnExpression("'${football.data.provider:odds-api}' != 'odds-api'")
@RequiredArgsConstructor
public class MatchResultSyncScheduler {

    private final MatchResultSyncService matchResultSyncService;

    @Scheduled(fixedRateString = "${football.sync.interval-ms:360000}")
    public void syncResults() {
        matchResultSyncService.syncPendingResults();
    }
}
