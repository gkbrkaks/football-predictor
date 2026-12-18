package com.ninetyduel.config;

import com.ninetyduel.service.push.TesterReminderService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TesterReminderScheduler {

    private final TesterReminderService testerReminderService;

    /** Every day at 18:45 Turkish time; does nothing unless TESTER_REMINDER_UNTIL is set and not past. */
    @Scheduled(cron = "0 45 18 * * *", zone = "Europe/Istanbul")
    @SchedulerLock(name = "tester-reminder", lockAtMostFor = "PT30M")
    public void dailyReminder() {
        testerReminderService.sendDailyReminder();
    }
}
