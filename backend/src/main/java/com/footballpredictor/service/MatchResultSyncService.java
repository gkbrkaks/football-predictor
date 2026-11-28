package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.ExternalMatchDto;
import com.footballpredictor.service.football.ExternalMatchResultDto;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchResultSyncService {

    /** A match can only be finished ~105 min after kickoff; don't spend quota before that. */
    static final Duration EARLIEST_RESULT_AFTER_KICKOFF = Duration.ofMinutes(105);
    private static final int LOOKUP_CHUNK = 20;
    /** Matches still unresolved this long after kickoff are only re-checked every SLOW_RECHECK. */
    static final Duration FAST_CHECK_WINDOW = Duration.ofHours(3);
    static final Duration SLOW_RECHECK = Duration.ofHours(2);

    private final java.util.Map<Long, Instant> lastChecked = new java.util.concurrent.ConcurrentHashMap<>();

    private final MatchRepository matchRepository;
    private final MatchSyncService matchSyncService;
    private final FootballDataProvider footballDataProvider;
    private final PredictionService predictionService;
    private final ScoringService scoringService;
    private final com.footballpredictor.repository.CouponSelectionRepository couponSelectionRepository;
    private final Clock clock;
    private final com.footballpredictor.config.ActiveDataProvider activeProvider;

    /** Not transactional on purpose: provider calls happen outside DB transactions, writes commit per chunk. */
    public int syncPendingResults() {
        predictionService.lockStartedMatches();
        scoreCatchUp();

        Instant now = Instant.now(clock);
        List<Match> pending = matchRepository.findByDataProviderAndStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(
                activeProvider.name(),
                List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE, MatchStatus.POSTPONED),
                now.minus(EARLIEST_RESULT_AFTER_KICKOFF));
        if (pending.isEmpty()) {
            return 0; // nothing can have finished: no provider call
        }

        if (!footballDataProvider.supportsLookupByIds()) {
            return syncByDateRange(now);
        }
        List<Match> due = pending.stream().filter(m -> isDue(m, now)).toList();
        if (due.isEmpty()) {
            return 0;
        }
        due.forEach(m -> lastChecked.put(m.getId(), now));
        return syncByIds(due);
    }

    private boolean isDue(Match match, Instant now) {
        if (match.getKickoffAt().isAfter(now.minus(FAST_CHECK_WINDOW))) {
            return true;
        }
        Instant last = lastChecked.get(match.getId());
        return last == null || last.isBefore(now.minus(SLOW_RECHECK));
    }

    private void scoreCatchUp() {
        for (Match match : couponSelectionRepository.findSettledMatchesWithUnscoredSelections()) {
            scoringService.scoreFinishedMatch(match);
        }
    }

    private int syncByIds(List<Match> pending) {
        List<String> ids = pending.stream()
                .map(Match::getExternalId)
                .filter(id -> id != null && !id.isBlank())
                .toList();
        int updated = 0;
        for (int i = 0; i < ids.size(); i += LOOKUP_CHUNK) {
            List<ExternalMatchDto> fixtures = footballDataProvider.fetchMatchesByIds(
                    ids.subList(i, Math.min(ids.size(), i + LOOKUP_CHUNK)));
            updated += matchSyncService.upsertAll(fixtures);
        }
        log.info("Results sync: refreshed {} of {} overdue matches", updated, pending.size());
        return updated;
    }

    private int syncByDateRange(Instant now) {
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        int synced = 0;
        for (ExternalMatchResultDto result : footballDataProvider.fetchFinishedMatches(today.minusDays(3), today)) {
            Match match = matchSyncService.findOwn(result.getExternalId()).orElse(null);
            if (match != null && (match.getStatus() != MatchStatus.FINISHED || match.getResult() == null)) {
                matchSyncService.applyResult(result);
                synced++;
            }
        }
        return synced;
    }
}
