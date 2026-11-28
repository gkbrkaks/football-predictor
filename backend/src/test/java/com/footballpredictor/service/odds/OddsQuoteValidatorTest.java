package com.footballpredictor.service.odds;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.MatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class OddsQuoteValidatorTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final String KEY = "Bet365|ML||home";

    private MatchOddsStore store;
    private OddsQuoteValidator validator;
    private Match match;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        store = new MatchOddsStore(mapper, mock(MatchRepository.class));
        validator = new OddsQuoteValidator(store, 720, Clock.fixed(NOW, ZoneOffset.UTC));
        match = Match.builder().id(1L).homeTeam("A").awayTeam("B").kickoffAt(NOW.plus(1, ChronoUnit.DAYS)).build();
        store.persist(match, List.of(OddsMarketGroupResponse.builder()
                .marketName("ML")
                .options(List.of(
                        option(KEY, "home", "2.10"),
                        option("Bet365|ML||away", "away", "3.40")))
                .build()));
        match.setOddsFetchedAt(NOW.minus(10, ChronoUnit.MINUTES));
    }

    @Test
    void acceptsMatchingServerOdds() {
        OddsOptionResponse resolved = validator.resolve(match, KEY, new BigDecimal("2.1"));
        assertThat(resolved.getOdds()).isEqualByComparingTo("2.10");
        assertThat(resolved.getOutcome()).isEqualTo("home");
    }

    @Test
    void rejectsTamperedOdds() {
        assertThatThrownBy(() -> validator.resolve(match, KEY, new BigDecimal("500")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Oran değişti")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void rejectsUnknownSelectionKey() {
        assertThatThrownBy(() -> validator.resolve(match, "Fake|ML||home", new BigDecimal("2.10")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("artık mevcut değil");
    }

    @Test
    void rejectsStaleOdds() {
        match.setOddsFetchedAt(NOW.minus(13, ChronoUnit.HOURS));
        assertThatThrownBy(() -> validator.resolve(match, KEY, new BigDecimal("2.10")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("güncel değil");
    }

    @Test
    void rejectsMatchWithoutOdds() {
        match.setOddsJson(null);
        assertThatThrownBy(() -> validator.resolve(match, KEY, new BigDecimal("2.10")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("oran bulunamadı");
    }

    @Test
    void parsesCorrectScoreAndBuildsLabel() {
        OddsOptionResponse cs = OddsOptionResponse.builder()
                .key("k").marketName("Correct Score").outcome("2-1").label("2-1 @ 9.5").odds(new BigDecimal("9.5"))
                .build();
        assertThat(OddsQuoteValidator.parseCorrectScore(cs)).containsExactly(2, 1);
        assertThat(OddsQuoteValidator.buildSelectionLabel(cs)).isEqualTo("Correct Score: 2-1");
    }

    private static OddsOptionResponse option(String key, String outcome, String odds) {
        return OddsOptionResponse.builder()
                .key(key).bookmaker("Bet365").marketName("ML").outcome(outcome)
                .label(outcome + " @ " + odds).odds(new BigDecimal(odds)).build();
    }
}
