package com.footballpredictor.service;

import com.footballpredictor.dto.response.MatchResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchOddsRepository;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.odds.MatchOddsStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {"football.sync.enabled=false", "football.data.provider=api-football",
        "football.data.api-football.priority-leagues=39, 203"})
@ActiveProfiles("test")
@Transactional
class MatchListAndRetentionIntegrationTest {

    @Autowired MatchService matchService;
    @Autowired MatchRetentionService retentionService;
    @Autowired MatchRepository matchRepository;
    @Autowired MatchOddsRepository matchOddsRepository;
    @Autowired MatchOddsStore matchOddsStore;

    private final User guest = User.builder().id(-1L).username("guest").email("g@g").build();

    @Test
    void listShowsOnlyActiveProviderWithinWindowWithMlOdds() {
        Match own = save("api-football", "l-1", Instant.now().plus(5, ChronoUnit.HOURS));
        own.setCompetitionExternalId("203");
        own.setCompetitionName("Süper Lig");
        matchRepository.save(own);
        save("legacy", "l-2", Instant.now().plus(5, ChronoUnit.HOURS));     // previous provider
        save("api-football", "l-3", Instant.now().plus(5, ChronoUnit.DAYS));        // outside 72h window
        save("api-football", "l-4", Instant.now().plus(6, ChronoUnit.HOURS));     // no odds => hidden
        matchOddsStore.persist(own, List.of(OddsMarketGroupResponse.builder().marketName("Match Winner")
                .options(List.of(option("home", "1.80"), option("draw", "3.40"), option("away", "4.50"))).build()));

        List<MatchResponse> list = matchService.listMatches(MatchStatus.SCHEDULED, guest);

        assertThat(list).extracting(MatchResponse::getId).containsExactly(own.getId());
        assertThat(list.get(0).getMlOdds().getHome().getOdds()).isEqualByComparingTo("1.80");
        assertThat(list.get(0).getCompetitionOrder()).isEqualTo(1); // 203 is 2nd in the configured list
    }

    @Test
    void retentionDeletesUnusedLegacyAndOldMatchesAndOddsOfStartedMatches() {
        Match legacyFuture = save("legacy", "r-1", Instant.now().plus(1, ChronoUnit.DAYS));
        Match oldOwn = save("api-football", "r-2", Instant.now().minus(40, ChronoUnit.DAYS));
        Match recentOwn = save("api-football", "r-3", Instant.now().minus(2, ChronoUnit.HOURS));
        Match upcomingOwn = save("api-football", "r-4", Instant.now().plus(2, ChronoUnit.HOURS));
        for (Match m : List.of(recentOwn, upcomingOwn)) {
            matchOddsStore.persist(m, List.of(OddsMarketGroupResponse.builder().marketName("Match Winner")
                    .options(List.of(option("home", "2.00"))).build()));
        }

        MatchRetentionService.Result result = retentionService.cleanup();

        assertThat(matchRepository.findById(legacyFuture.getId())).isEmpty();
        assertThat(matchRepository.findById(oldOwn.getId())).isEmpty();
        assertThat(matchRepository.findById(recentOwn.getId())).isPresent();
        assertThat(matchOddsRepository.findByMatchIdOrderBySortOrderAsc(recentOwn.getId())).isEmpty();
        assertThat(matchOddsRepository.findByMatchIdOrderBySortOrderAsc(upcomingOwn.getId())).hasSize(1);
        assertThat(result.matchesDeleted()).isGreaterThanOrEqualTo(2);
    }

    private Match save(String provider, String externalId, Instant kickoff) {
        return matchRepository.save(Match.builder().dataProvider(provider).externalId(externalId)
                .homeTeam("H").awayTeam("A").kickoffAt(kickoff).status(MatchStatus.SCHEDULED).build());
    }

    private static OddsOptionResponse option(String outcome, String odds) {
        return OddsOptionResponse.builder().key("B|Match Winner||" + outcome).bookmaker("B")
                .marketName("Match Winner").outcome(outcome).label(outcome).odds(new BigDecimal(odds)).build();
    }
}
