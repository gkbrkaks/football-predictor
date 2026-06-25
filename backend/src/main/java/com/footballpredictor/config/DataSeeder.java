package com.footballpredictor.config;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.MatchRepository;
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

    private final LeagueRepository leagueRepository;
    private final MatchRepository matchRepository;

    @Override
    public void run(String... args) {
        if (leagueRepository.count() > 0) {
            return;
        }

        leagueRepository.save(League.builder()
                .name("Global League")
                .season("2025/26")
                .active(true)
                .build());

        Instant now = Instant.now();

        matchRepository.save(Match.builder()
                .externalId("mock-001")
                .homeTeam("Galatasaray")
                .awayTeam("Fenerbahçe")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());

        matchRepository.save(Match.builder()
                .externalId("mock-002")
                .homeTeam("Beşiktaş")
                .awayTeam("Trabzonspor")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());

        matchRepository.save(Match.builder()
                .externalId("mock-003")
                .homeTeam("Real Madrid")
                .awayTeam("Barcelona")
                .kickoffAt(now.plus(7, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());
    }
}
