package com.footballpredictor.service.odds;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class MatchOddsStoreIntegrationTest {

    @Autowired MatchOddsStore store;
    @Autowired MatchRepository matchRepository;

    @Test
    void persistTracksPriceMovementAndRemovesStaleSelections() {
        Match match = matchRepository.save(Match.builder().externalId("s-1").homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().plusSeconds(86400)).status(MatchStatus.SCHEDULED).build());

        store.persist(match, List.of(ml(option("home", "2.10"), option("draw", "3.30"), option("away", "3.50"))));
        assertThat(store.hasOdds(match)).isTrue();
        assertThat(store.readMlOdds(match).getHome().getOdds()).isEqualByComparingTo("2.10");

        store.persist(match, List.of(ml(option("home", "1.95"), option("away", "3.50"))));

        OddsOptionResponse home = store.findOption(match, "B|ML||home").orElseThrow();
        assertThat(home.getOdds()).isEqualByComparingTo("1.95");
        assertThat(home.getPreviousOdds()).isEqualByComparingTo("2.10");
        assertThat(store.findOption(match, "B|ML||away").orElseThrow().getPreviousOdds()).isNull();
        assertThat(store.findOption(match, "B|ML||draw")).isEmpty();
        assertThat(store.readMarkets(match)).singleElement()
                .satisfies(g -> assertThat(g.getOptions()).hasSize(2));
    }

    @Test
    void legacyJsonIsStillReadable() {
        Match match = matchRepository.save(Match.builder().externalId("s-2").homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().plusSeconds(86400)).status(MatchStatus.SCHEDULED)
                .oddsJson("[{\"marketName\":\"ML\",\"options\":[{\"key\":\"B|ML||home\",\"marketName\":\"ML\",\"outcome\":\"home\",\"odds\":2.5}]}]")
                .build());
        assertThat(store.hasOdds(match)).isTrue();
        assertThat(store.findOption(match, "B|ML||home").orElseThrow().getOdds()).isEqualByComparingTo("2.5");
    }

    private static OddsMarketGroupResponse ml(OddsOptionResponse... options) {
        return OddsMarketGroupResponse.builder().marketName("ML").options(List.of(options)).build();
    }

    private static OddsOptionResponse option(String outcome, String odds) {
        return OddsOptionResponse.builder().key("B|ML||" + outcome).bookmaker("B").marketName("ML")
                .outcome(outcome).label(outcome).odds(new BigDecimal(odds)).build();
    }
}
