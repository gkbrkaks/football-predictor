package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Makes sure no coupon stays open forever:
 * postponed matches not played within the grace period, and matches with no result long after kickoff,
 * are cancelled and their selections voided.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OverdueMatchService {

    static final Duration RESULT_LOOKUP_AFTER = Duration.ofHours(3);
    static final Duration POSTPONED_GRACE = Duration.ofHours(48);
    static final Duration NO_RESULT_GRACE = Duration.ofHours(72);
    private static final int MAX_LOOKUPS_PER_RUN = 5;

    private final MatchRepository matchRepository;
    private final MatchSyncService matchSyncService;
    private final ScoringService scoringService;
    private final FootballDataProvider footballDataProvider;
    private final Clock clock;

    @Transactional
    public int resolveOverdueMatches() {
        Instant now = Instant.now(clock);
        int resolved = 0;

        for (Match match : matchRepository.findByStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(
                List.of(MatchStatus.POSTPONED), now.minus(POSTPONED_GRACE))) {
            cancel(match, "postponed > " + POSTPONED_GRACE.toHours() + "h");
            resolved++;
        }

        List<Match> overdue = matchRepository.findByStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(
                List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE), now.minus(RESULT_LOOKUP_AFTER));
        int lookups = 0;
        for (Match match : overdue) {
            if (match.getExternalId() != null && lookups < MAX_LOOKUPS_PER_RUN) {
                lookups++;
                var result = footballDataProvider.fetchMatchResult(match.getExternalId());
                if (result.isPresent()) {
                    matchSyncService.applyResult(result.get());
                    resolved++;
                    continue;
                }
            }
            if (match.getKickoffAt().isBefore(now.minus(NO_RESULT_GRACE))) {
                cancel(match, "no result " + NO_RESULT_GRACE.toHours() + "h after kickoff");
                resolved++;
            }
        }
        return resolved;
    }

    private void cancel(Match match, String reason) {
        log.warn("Cancelling match {} ({} - {}): {}", match.getId(), match.getHomeTeam(), match.getAwayTeam(), reason);
        match.setStatus(MatchStatus.CANCELLED);
        matchRepository.save(match);
        scoringService.settleVoidMatch(match);
    }
}
