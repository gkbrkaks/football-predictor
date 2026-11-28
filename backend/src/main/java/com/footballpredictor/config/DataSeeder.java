package com.footballpredictor.config;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.GlobalLeagueService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final GlobalLeagueService globalLeagueService;
    private final MatchRepository matchRepository;
    private final ActiveDataProvider activeDataProvider;

    @Override
    public void run(String... args) {
        globalLeagueService.ensureGlobalLeague();

        if (matchRepository.count() > 0) {
            return;
        }

        Instant now = Instant.now();

        matchRepository.save(Match.builder()
                .dataProvider(activeDataProvider.name())
                .externalId("mock-001")
                .homeTeam("Galatasaray")
                .awayTeam("Fenerbahçe")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());

        matchRepository.save(Match.builder()
                .dataProvider(activeDataProvider.name())
                .externalId("mock-002")
                .homeTeam("Beşiktaş")
                .awayTeam("Trabzonspor")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());

        matchRepository.save(Match.builder()
                .dataProvider(activeDataProvider.name())
                .externalId("mock-003")
                .homeTeam("Real Madrid")
                .awayTeam("Barcelona")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());
    }
}
