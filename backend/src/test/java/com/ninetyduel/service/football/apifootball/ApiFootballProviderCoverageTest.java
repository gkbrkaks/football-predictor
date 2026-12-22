package com.ninetyduel.service.football.apifootball;

import com.ninetyduel.service.football.ExternalMatchDto;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.*;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class ApiFootballProviderCoverageTest {

    @Test
    void priorityLeaguesAreKeptEvenWithoutOddsCoverage() {
        ApiFootballClient client = mock(ApiFootballClient.class);
        ApiFootballProperties props = new ApiFootballProperties();
        props.setLeagues(List.of("all"));
        props.setOnlyLeaguesWithOdds(true);
        props.setPriorityLeagues(List.of("203", "206"));

        when(client.leagues(anyMap())).thenReturn(List.of(
                league(203L, true), league(206L, false), league(999L, false), league(39L, true)));
        when(client.fixtures(anyMap())).thenReturn(List.of(
                fixture(1L, 206L), fixture(2L, 999L), fixture(3L, 39L)));

        ApiFootballProvider provider = new ApiFootballProvider(client, props,
                Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC));
        LocalDate day = LocalDate.parse("2026-12-22");

        assertThat(provider.fetchUpcomingMatches(day, day))
                .extracting(ExternalMatchDto::getCompetitionExternalId)
                .containsExactlyInAnyOrder("206", "39");
    }

    private static LeagueItem league(Long id, boolean odds) {
        return new LeagueItem(new League(id, "L" + id, "TR", null, null, 2026, null), null,
                List.of(new Season(2026, true, new Coverage(odds))));
    }

    private static FixtureItem fixture(Long id, Long leagueId) {
        return new FixtureItem(new Fixture(id, "2026-12-22T17:30:00+00:00", new Status("Not Started", "NS", null)),
                new League(leagueId, "L" + leagueId, "TR", null, null, 2026, "5th Round"),
                new Teams(new Team(10L, "A", null), new Team(11L, "B", null)), new Goals(null, null), null);
    }
}
