package com.ninetyduel.service;

import com.ninetyduel.entity.Match;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.repository.MatchRepository;
import com.ninetyduel.service.football.FootballDataProvider;
import com.ninetyduel.service.odds.OddsProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;

/** Opening matches and odds must never spend provider quota: refreshing is background work only. */
@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class UserTrafficNeverCallsProviderTest {

    @MockBean OddsProvider oddsProvider;
    @MockBean FootballDataProvider footballDataProvider;
    @Autowired MatchService matchService;
    @Autowired MatchOddsService matchOddsService;
    @Autowired MatchRepository matchRepository;

    @Test
    void matchListAndOddsReadOnlyStoredData() {
        Match noOdds = matchRepository.save(Match.builder()
                .externalId("u-" + UUID.randomUUID()).dataProvider("mock")
                .homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().plus(5, ChronoUnit.HOURS))
                .status(MatchStatus.SCHEDULED).build());

        matchService.listMatches(MatchStatus.SCHEDULED, new User());
        matchOddsService.getMatchOdds(noOdds.getId());

        verifyNoInteractions(oddsProvider, footballDataProvider);
    }
}
