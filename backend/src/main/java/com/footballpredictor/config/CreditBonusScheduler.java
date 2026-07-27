package com.footballpredictor.config;

import com.footballpredictor.service.CreditBonusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class CreditBonusScheduler {

    private final CreditBonusService creditBonusService;

    @Scheduled(cron = "0 0 * * * *")
    public void hourlyBonus() {
        log.debug("Running hourly credit bonus job");
        creditBonusService.grantHourlyBonuses();
    }

    @Scheduled(cron = "0 */15 * * * *")
    public void quarterHourBonus() {
        log.debug("Running 15-minute credit bonus job");
        creditBonusService.grantQuarterHourBonuses();
    }
}
