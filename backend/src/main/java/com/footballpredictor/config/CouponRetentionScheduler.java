package com.footballpredictor.config;

import com.footballpredictor.service.CouponService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class CouponRetentionScheduler {

    private final CouponService couponService;

    /** 7 günden eski kuponları temizle (son 1 hafta saklanır). */
    @Scheduled(cron = "0 30 3 * * *")
    @SchedulerLock(name = "coupon-retention")
    public void purgeOldCoupons() {
        int deleted = couponService.purgeExpiredHistory();
        if (deleted > 0) {
            log.info("Purged {} coupons older than {} days", deleted, CouponService.HISTORY_RETENTION_DAYS);
        }
    }
}
