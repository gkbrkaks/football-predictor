package com.ninetyduel.service;

import com.ninetyduel.entity.Match;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.PredictionPick;
import com.ninetyduel.repository.MatchRepository;
import com.ninetyduel.service.football.ExternalMatchDto;
import com.ninetyduel.service.football.FootballDataProvider;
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

    @Test
    void liveFeedUpdatesTheRunningScoreWithoutSettlingAndSkipsIdLookups() {
        when(provider.supportsLiveFeed()).thenReturn(true);
        when(provider.supportsLookupByIds()).thenReturn(true);
        Match match = save("live-1", Instant.now().minus(30, ChronoUnit.MINUTES));
        when(provider.fetchLiveMatches()).thenReturn(java.util.Optional.of(List.of(
                live("live-1", 1, 0), live("not-ours", 2, 2))));

        assertThat(resultSync.syncLiveScores()).isEqualTo(1);

        Match m = matchRepository.findById(match.getId()).orElseThrow();
        assertThat(m.getStatus()).isEqualTo(MatchStatus.LIVE);
        assertThat(m.getHomeScore()).isEqualTo(1);
        assertThat(m.getResult()).isNull();
        assertThat(resultSync.syncPendingResults()).isZero(); // still in play: no id lookup
        verify(provider, never()).fetchMatchesByIds(anyList());
    }

    @Test
    void matchThatLeftTheLiveFeedIsLookedUpRightAway() {
        when(provider.supportsLiveFeed()).thenReturn(true);
        when(provider.supportsLookupByIds()).thenReturn(true);
        Match match = save("live-2", Instant.now().minus(100, ChronoUnit.MINUTES)); // before the old 105 min rule
        when(provider.fetchLiveMatches()).thenReturn(java.util.Optional.of(List.of()));
        when(provider.fetchMatchesByIds(anyList())).thenReturn(List.of(dto("live-2", MatchStatus.FINISHED, 2, 1)));

        resultSync.syncLiveScores();
        assertThat(resultSync.syncPendingResults()).isEqualTo(1);

        Match m = matchRepository.findById(match.getId()).orElseThrow();
        assertThat(m.getStatus()).isEqualTo(MatchStatus.FINISHED);
        assertThat(m.getResult()).isEqualTo(PredictionPick.H);
    }

    @Test
    void noLiveCallWhileNoneOfOurMatchesCanBeInPlay() {
        when(provider.supportsLiveFeed()).thenReturn(true);
        save("later", Instant.now().plus(2, ChronoUnit.DAYS));

        assertThat(resultSync.syncLiveScores()).isZero();
        verify(provider, never()).fetchLiveMatches();
    }

    private static ExternalMatchDto live(String id, int home, int away) {
        return ExternalMatchDto.builder().externalId(id).homeTeam("H").awayTeam("A")
                .kickoffAt(Instant.now().minus(30, ChronoUnit.MINUTES)).status(MatchStatus.LIVE)
                .homeScore(home).awayScore(away).build();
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
