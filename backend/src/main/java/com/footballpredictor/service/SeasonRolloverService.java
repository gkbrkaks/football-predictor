package com.footballpredictor.service;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.Season;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.SeasonRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Keeps the active season in line with the calendar (football season: 1 July - 30 June, e.g. "2026/27").
 * The season is a label for leagues; scores and rankings are not reset. Existing private / public
 * leagues keep the season they were created in, the global league moves on.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SeasonRolloverService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private final SeasonRepository seasonRepository;
    private final LeagueRepository leagueRepository;
    private final Clock clock;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        rollover();
    }

    @Scheduled(cron = "0 5 3 * * *", zone = "Europe/Istanbul")
    @SchedulerLock(name = "season-rollover")
    public void daily() {
        rollover();
    }

    @Transactional
    public Season rollover() {
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        int startYear = today.getMonthValue() >= 7 ? today.getYear() : today.getYear() - 1;
        String name = seasonName(startYear);

        Season current = seasonRepository.findByName(name).orElseGet(() -> {
            log.info("Creating season {}", name);
            return seasonRepository.save(Season.builder()
                    .name(name)
                    .startDate(LocalDate.of(startYear, 7, 1))
                    .endDate(LocalDate.of(startYear + 1, 6, 30))
                    .active(true)
                    .build());
        });
        for (Season s : seasonRepository.findAll()) {
            boolean shouldBeActive = s.getId().equals(current.getId());
            if (s.isActive() != shouldBeActive) {
                s.setActive(shouldBeActive);
                seasonRepository.save(s);
            }
        }
        leagueRepository.findFirstByLeagueTypeAndActiveTrue(LeagueType.GLOBAL).ifPresent(global -> {
            if (!name.equals(global.getSeason())) {
                log.info("Global league moves to season {}", name);
                global.setSeason(name);
                global.setSeasonRef(current);
                leagueRepository.save(global);
            }
        });
        return current;
    }

    static String seasonName(int startYear) {
        return startYear + "/" + String.format("%02d", (startYear + 1) % 100);
    }
}
