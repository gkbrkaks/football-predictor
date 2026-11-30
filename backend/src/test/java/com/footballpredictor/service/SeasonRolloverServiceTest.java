package com.footballpredictor.service;

import com.footballpredictor.entity.Season;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.SeasonRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class SeasonRolloverServiceTest {

    @Autowired SeasonRepository seasonRepository;
    @Autowired LeagueRepository leagueRepository;
    @Autowired GlobalLeagueService globalLeagueService;

    @Test
    void seasonNames() {
        assertThat(SeasonRolloverService.seasonName(2026)).isEqualTo("2026/27");
        assertThat(SeasonRolloverService.seasonName(2099)).isEqualTo("2099/00");
    }

    @Test
    void rollsOverOnFirstOfJulyAndMovesTheGlobalLeague() {
        globalLeagueService.ensureGlobalLeague();
        Season june = service("2027-06-30T12:00:00Z").rollover();
        assertThat(june.getName()).isEqualTo("2026/27");

        Season july = service("2027-07-01T12:00:00Z").rollover();
        assertThat(july.getName()).isEqualTo("2027/28");
        assertThat(seasonRepository.findFirstByActiveTrueOrderByStartDateDesc().orElseThrow().getName()).isEqualTo("2027/28");
        assertThat(seasonRepository.findAll().stream().filter(Season::isActive)).hasSize(1);
        assertThat(leagueRepository.findFirstByLeagueTypeAndActiveTrue(LeagueType.GLOBAL).orElseThrow().getSeason())
                .isEqualTo("2027/28");

        // idempotent
        assertThat(service("2027-07-02T12:00:00Z").rollover().getId()).isEqualTo(july.getId());
    }

    private SeasonRolloverService service(String now) {
        return new SeasonRolloverService(seasonRepository, leagueRepository, Clock.fixed(Instant.parse(now), ZoneOffset.UTC));
    }
}
