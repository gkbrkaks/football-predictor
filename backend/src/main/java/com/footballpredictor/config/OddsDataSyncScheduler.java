package com.footballpredictor.config;

import com.footballpredictor.service.OddsDataSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@ConditionalOnExpression("${football.demo-cycle.enabled:false} == false")
@RequiredArgsConstructor
@Slf4j
public class OddsDataSyncScheduler {

    private final OddsDataSyncService oddsDataSyncService;

    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        log.info("Initial odds-api sync on startup");
        oddsDataSyncService.runStartupSync();
    }

    @Scheduled(fixedRateString = "${football.sync.interval-ms:120000}")
    public void scheduledSync() {
        oddsDataSyncService.runScheduledSync();
    }
}
