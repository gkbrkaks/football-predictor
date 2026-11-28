package com.footballpredictor.config;

import com.footballpredictor.service.MatchRetentionService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MatchRetentionScheduler {

    private final MatchRetentionService matchRetentionService;

    @Scheduled(cron = "0 10 4 * * *")
    @SchedulerLock(name = "match-retention")
    public void cleanup() {
        matchRetentionService.cleanup();
    }
}
