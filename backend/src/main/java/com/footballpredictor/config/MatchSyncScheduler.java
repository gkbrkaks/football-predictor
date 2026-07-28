package com.footballpredictor.config;

import com.footballpredictor.service.MatchSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "football.demo-cycle.enabled", havingValue = "false", matchIfMissing = true)
@ConditionalOnExpression("'${football.data.provider:odds-api}' != 'odds-api'")
@RequiredArgsConstructor
@Slf4j
public class MatchSyncScheduler {

    private final MatchSyncService matchSyncService;

    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        log.info("Initial football match sync on startup");
        matchSyncService.syncUpcomingMatches();
    }

    @Scheduled(fixedRateString = "${football.sync.matches-interval-ms:600000}")
    public void syncUpcomingMatches() {
        matchSyncService.syncUpcomingMatches();
    }
}
