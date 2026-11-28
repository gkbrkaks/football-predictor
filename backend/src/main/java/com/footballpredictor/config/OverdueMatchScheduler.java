package com.footballpredictor.config;

import com.footballpredictor.service.OverdueMatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("${football.demo-cycle.enabled:false} == false")
@RequiredArgsConstructor
@Slf4j
public class OverdueMatchScheduler {

    private final OverdueMatchService overdueMatchService;

    @Scheduled(cron = "0 20 * * * *")
    @SchedulerLock(name = "overdue-matches")
    public void resolveOverdue() {
        int resolved = overdueMatchService.resolveOverdueMatches();
        if (resolved > 0) {
            log.info("Resolved {} overdue matches", resolved);
        }
    }
}
