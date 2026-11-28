package com.footballpredictor.config;

import com.footballpredictor.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Catches renewals / cancellations whose store notification was missed. */
@Component
@RequiredArgsConstructor
@Slf4j
public class PremiumReconcileScheduler {

    private final PremiumService premiumService;

    @Scheduled(cron = "0 40 * * * *")
    @SchedulerLock(name = "premium-reconcile")
    public void reconcile() {
        int updated = premiumService.reconcile();
        if (updated > 0) {
            log.info("Premium reconcile: {} subscriptions refreshed", updated);
        }
    }
}
