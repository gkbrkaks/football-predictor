package com.footballpredictor.config;

import com.footballpredictor.service.CreditBonusService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreditBonusScheduler {

    private final CreditBonusService creditBonusService;

    /**
     * Hourly so that Monday 00:00 is picked up right away and a missed Monday is caught up;
     * each wallet gets the weekly credit only once per week.
     */
    @Scheduled(cron = "0 0 * * * *", zone = "Europe/Istanbul")
    @SchedulerLock(name = "weekly-credit")
    public void weeklyCredit() {
        creditBonusService.grantWeeklyCredits();
    }
}
