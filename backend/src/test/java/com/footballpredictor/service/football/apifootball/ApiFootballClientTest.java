package com.footballpredictor.service.football.apifootball;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.service.football.ExternalMatchDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ApiFootballClientTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);

    private MockRestServiceServer server;
    private ApiFootballClient client;
    private ApiFootballProperties properties;

    @BeforeEach
    void setUp() {
        properties = new ApiFootballProperties();
        properties.setApiKey("secret-key");
        properties.setLeagues(List.of("203"));
        properties.setMinRequestIntervalMs(0);
        properties.setDailyRequestReserve(10);
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ApiFootballClient(properties, new ObjectMapper(), builder);
    }

    @Test
    void fetchesFixturesWithHeaderKeyAndMapsStatuses() throws Exception {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://v3.football.api-sports.io/fixtures")))
                .andExpect(header("x-apisports-key", "secret-key"))
                .andExpect(queryParam("league", "203"))
                .andExpect(queryParam("season", "2026"))
                .andRespond(withSuccess(json("apifootball/fixtures.json"), MediaType.APPLICATION_JSON)
                        .header("x-ratelimit-requests-remaining", "87"));

        ApiFootballProvider provider = new ApiFootballProvider(client, properties, CLOCK);
        List<ExternalMatchDto> matches = provider.fetchUpcomingMatches(LocalDate.parse("2026-11-26"), LocalDate.parse("2026-12-05"));
        server.verify();

        assertThat(matches).hasSize(4);
        ExternalMatchDto upcoming = matches.get(0);
        assertThat(upcoming.getExternalId()).isEqualTo("1001");
        assertThat(upcoming.getStatus()).isEqualTo(MatchStatus.SCHEDULED);
        assertThat(upcoming.getKickoffAt()).isEqualTo(Instant.parse("2026-11-29T17:00:00Z"));
        assertThat(upcoming.getCompetitionName()).isEqualTo("Süper Lig");
        assertThat(upcoming.getCompetitionSeason()).isEqualTo(2026);
        assertThat(upcoming.getCompetitionLogo()).endsWith("/leagues/203.png");
        assertThat(upcoming.getCompetitionFlag()).endsWith("/flags/tr.svg");
        assertThat(upcoming.getHomeLogo()).endsWith("/645.png");

        // after extra time, bets are settled on the 90-minute score (1-1), not 2-1
        ExternalMatchDto aet = matches.get(1);
        assertThat(aet.getStatus()).isEqualTo(MatchStatus.FINISHED);
        assertThat(aet.getHomeScore()).isEqualTo(1);
        assertThat(aet.getAwayScore()).isEqualTo(1);
        assertThat(aet.getResult()).isEqualTo(PredictionPick.D);

        assertThat(matches.get(2).getStatus()).isEqualTo(MatchStatus.POSTPONED);
        assertThat(matches.get(3).getResult()).isEqualTo(PredictionPick.A);
        assertThat(client.remainingToday()).isEqualTo(87);
    }

    @Test
    void errorsInBodyYieldEmptyResultAndStopCallsWhenQuotaIsGone() {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://v3.football.api-sports.io/fixtures")))
                .andRespond(withSuccess("""
                        {"errors": {"requests": "You have reached the request limit for the day"},
                         "results": 0, "paging": {"current": 1, "total": 1}, "response": []}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.fixtures(Map.of("id", "1"))).isEmpty();
        // quota exhausted => no further HTTP calls (server would fail on an unexpected request)
        assertThat(client.fixtures(Map.of("id", "2"))).isEmpty();
        server.verify();
    }

    @Test
    void lowPriorityOddsCallsAreSkippedNearQuotaReserve() throws Exception {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://v3.football.api-sports.io/fixtures")))
                .andRespond(withSuccess(json("apifootball/fixtures.json"), MediaType.APPLICATION_JSON)
                        .header("x-ratelimit-requests-remaining", "5"));
        client.fixtures(Map.of("id", "1001"));

        assertThat(client.odds(Map.of("fixture", "1001"))).isEmpty(); // no request sent
        server.verify();
    }

    @Test
    void oddsProviderGroupsByLeagueAndDate() throws Exception {
        properties.setFixtureFallback(false);
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://v3.football.api-sports.io/odds")))
                .andExpect(queryParam("league", "203"))
                .andExpect(queryParam("date", "2026-11-29"))
                .andExpect(queryParam("bookmaker", "8"))
                .andRespond(withSuccess(json("apifootball/odds.json"), MediaType.APPLICATION_JSON));

        ApiFootballOddsProvider provider = new ApiFootballOddsProvider(client, properties, CLOCK);
        Map<String, List<OddsMarketGroupResponse>> odds = provider.fetchOdds(List.of(
                match(1L, "1001", "2026-11-29T17:00:00Z"),
                match(2L, "1005", "2026-11-29T20:00:00Z")));
        server.verify();

        assertThat(odds).containsOnlyKeys("1001");
        List<String> markets = odds.get("1001").stream().map(OddsMarketGroupResponse::getMarketName).toList();
        assertThat(markets).containsExactly("Match Winner", "Goals Over/Under", "Both Teams Score",
                "Exact Score", "Double Chance", "Asian Handicap");

        OddsOptionResponse home = odds.get("1001").get(0).getOptions().get(0);
        assertThat(home.getKey()).isEqualTo("Bet365|Match Winner||home");
        assertThat(home.getPick()).isEqualTo(PredictionPick.H);
        assertThat(home.getOdds()).isEqualByComparingTo("2.10");
    }

    @Test
    void fixturesMissingFromLeagueDateCallAreFetchedDirectly() throws Exception {
        properties.setFixtureFallback(true);
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/odds?league=203")))
                .andRespond(withSuccess(json("apifootball/odds.json"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/odds?fixture=1005")))
                .andRespond(withSuccess(json("apifootball/odds.json").replace("\"id\": 1001", "\"id\": 1005"),
                        MediaType.APPLICATION_JSON));

        ApiFootballOddsProvider provider = new ApiFootballOddsProvider(client, properties, CLOCK);
        Map<String, List<OddsMarketGroupResponse>> odds = provider.fetchOdds(List.of(
                match(1L, "1001", "2026-11-29T17:00:00Z"),
                match(2L, "1005", "2026-11-29T20:00:00Z")));
        server.verify();

        assertThat(odds).containsOnlyKeys("1001", "1005");
    }

    @Test
    void allLeaguesModeFetchesPerDayAndSkipsLeaguesWithoutOddsCoverage() throws Exception {
        properties.setLeagues(List.of("all"));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/leagues?current=true")))
                .andRespond(withSuccess("""
                        {"errors": [], "results": 2, "paging": {"current": 1, "total": 1}, "response": [
                          {"league": {"id": 203, "name": "Süper Lig"}, "country": {"name": "Turkey"},
                           "seasons": [{"year": 2026, "current": true, "coverage": {"odds": true}}]},
                          {"league": {"id": 999, "name": "Amateur"}, "country": {"name": "X"},
                           "seasons": [{"year": 2026, "current": true, "coverage": {"odds": false}}]}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        String otherLeague = json("apifootball/fixtures.json").replace("\"id\": 1004", "\"id\": 1099")
                .replaceFirst("\"league\": \\{\"id\": 203", "\"league\": {\"id\": 999");
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/fixtures?date=2026-11-28")))
                .andRespond(withSuccess(json("apifootball/fixtures.json"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/fixtures?date=2026-11-29")))
                .andRespond(withSuccess(otherLeague, MediaType.APPLICATION_JSON));

        ApiFootballProvider provider = new ApiFootballProvider(client, properties, CLOCK);
        List<ExternalMatchDto> matches = provider.fetchUpcomingMatches(
                LocalDate.parse("2026-11-28"), LocalDate.parse("2026-11-29"));
        server.verify();

        // day 1: 4 fixtures of league 203; day 2: first fixture moved to league 999 (no odds) => skipped
        assertThat(matches).hasSize(7);
        assertThat(matches).allMatch(m -> "203".equals(m.getCompetitionExternalId()));
    }

    @Test
    void leagueModeFlagsAndDisplayOrder() {
        properties.setLeagues(List.of("203", " 39"));
        assertThat(properties.isAllLeagues()).isFalse();
        assertThat(properties.leagueIds()).containsExactly(203L, 39L);
        properties.setLeagues(List.of("all"));
        assertThat(properties.isAllLeagues()).isTrue();
        properties.setPriorityLeagues(List.of("39", "203"));
        assertThat(properties.displayOrder()).containsExactly("39", "203");
    }

    private static Match match(Long id, String externalId, String kickoff) {
        return Match.builder().id(id).externalId(externalId).competitionExternalId("203").competitionSeason(2026)
                .kickoffAt(Instant.parse(kickoff)).homeTeam("H").awayTeam("A").build();
    }

    static String json(String path) throws Exception {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }

}
