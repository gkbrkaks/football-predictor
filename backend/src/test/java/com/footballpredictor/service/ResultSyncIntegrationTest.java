package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.ExternalMatchDto;
import com.footballpredictor.service.football.FootballDataProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class ResultSyncIntegrationTest {

    @MockBean FootballDataProvider provider;
    @Autowired MatchResultSyncService resultSync;
    @Autowired MatchRepository matchRepository;

    @Test
    void noApiCallWhenNothingCanHaveFinished() {
        when(provider.supportsLookupByIds()).thenReturn(true);
        save("r-future", Instant.now().minus(30, ChronoUnit.MINUTES));

        assertThat(resultSync.syncPendingResults()).isZero();
        verify(provider, never()).fetchMatchesByIds(anyList());
    }

    @Test
    void overdueMatchesAreLookedUpByIdAndUpdated() {
        when(provider.supportsLookupByIds()).thenReturn(true);
        Match finished = save("r-1", Instant.now().minus(3, ChronoUnit.HOURS));
        Match cancelled = save("r-2", Instant.now().minus(3, ChronoUnit.HOURS));
        when(provider.fetchMatchesByIds(anyList())).thenReturn(List.of(
                dto("r-1", MatchStatus.FINISHED, 2, 0),
                dto("r-2", MatchStatus.CANCELLED, null, null)));

        assertThat(resultSync.syncPendingResults()).isEqualTo(2);

        Match f = matchRepository.findById(finished.getId()).orElseThrow();
        assertThat(f.getStatus()).isEqualTo(MatchStatus.FINISHED);
        assertThat(f.getResult()).isEqualTo(PredictionPick.H);
        assertThat(matchRepository.findById(cancelled.getId()).orElseThrow().getStatus())
                .isEqualTo(MatchStatus.CANCELLED);
    }

    @Test
    void matchesOfAnotherProviderAreNeverLookedUp() {
        when(provider.supportsLookupByIds()).thenReturn(true);
        matchRepository.save(Match.builder().externalId("12345").dataProvider("legacy").homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().minus(3, ChronoUnit.HOURS)).status(MatchStatus.SCHEDULED).build());

        assertThat(resultSync.syncPendingResults()).isZero();
        verify(provider, never()).fetchMatchesByIds(anyList());
    }

    private Match save(String externalId, Instant kickoff) {
        return matchRepository.save(Match.builder().externalId(externalId).dataProvider("mock").homeTeam("H").awayTeam("A")
                .kickoffAt(kickoff).status(MatchStatus.SCHEDULED).build());
    }

    private static ExternalMatchDto dto(String id, MatchStatus status, Integer home, Integer away) {
        return ExternalMatchDto.builder().externalId(id).homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().minus(3, ChronoUnit.HOURS)).status(status)
                .homeScore(home).awayScore(away)
                .result(home == null ? null : home > away ? PredictionPick.H : home < away ? PredictionPick.A : PredictionPick.D)
                .build();
    }
}
