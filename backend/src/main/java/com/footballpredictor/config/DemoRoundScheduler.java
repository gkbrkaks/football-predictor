package com.footballpredictor.config;

import com.footballpredictor.service.DemoRoundService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "football.demo-cycle.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DemoRoundScheduler {

    private final DemoRoundService demoRoundService;

    @Scheduled(fixedRate = 5000)
    @SchedulerLock(name = "demo-round-tick", lockAtMostFor = "PT1M")
    public void tick() {
        demoRoundService.tick();
    }
}
