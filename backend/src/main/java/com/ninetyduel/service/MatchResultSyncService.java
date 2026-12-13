package com.ninetyduel.service;

import com.ninetyduel.entity.Match;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.repository.MatchRepository;
import com.ninetyduel.service.football.ExternalMatchDto;
import com.ninetyduel.service.football.ExternalMatchResultDto;
import com.ninetyduel.service.football.FootballDataProvider;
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

    /** Without a live feed a match can only be finished ~105 min after kickoff; don't spend quota before that. */
    static final Duration EARLIEST_RESULT_AFTER_KICKOFF = Duration.ofMinutes(105);
    /** With a live feed: a match that kicked off this long ago and is not in the feed is checked by id. */
    static final Duration LIVE_FEED_GRACE = Duration.ofMinutes(5);
    /** The live feed counts as current for this long after its last successful call. */
    static final Duration LIVE_FEED_FRESH = Duration.ofMinutes(2);
    /** Live polling looks at matches that kicked off within this window (extra time, delays included). */
    static final Duration LIVE_WINDOW = Duration.ofHours(4);
    private static final int LOOKUP_CHUNK = 20;
    /** Matches still unresolved this long after kickoff are only re-checked every SLOW_RECHECK. */
    static final Duration FAST_CHECK_WINDOW = Duration.ofHours(4);
    static final Duration SLOW_RECHECK = Duration.ofHours(2);
    /** Without a fresh live feed, overdue matches are re-checked at most this often. */
    static final Duration NO_FEED_RECHECK = Duration.ofMinutes(10);

    private final java.util.Map<Long, Instant> lastChecked = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile java.util.Set<String> liveExternalIds = java.util.Set.of();
    private volatile Instant liveFeedAt = Instant.EPOCH;

    private final MatchRepository matchRepository;
    private final MatchSyncService matchSyncService;
    private final FootballDataProvider footballDataProvider;
    private final PredictionService predictionService;
    private final ScoringService scoringService;
    private final com.ninetyduel.repository.CouponSelectionRepository couponSelectionRepository;
    private final Clock clock;
    private final com.ninetyduel.config.ActiveDataProvider activeProvider;

    /**
     * Live scores: one provider call returns every fixture in play; only our own matches are updated.
     * Skipped (no call) when none of our matches can be in play.
     */
    public int syncLiveScores() {
        if (!footballDataProvider.supportsLiveFeed()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        List<Match> candidates = matchRepository.findByDataProviderAndStatusInAndKickoffAtBetweenOrderByKickoffAtAsc(
                activeProvider.name(), List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE),
                now.minus(LIVE_WINDOW), now.plus(Duration.ofMinutes(2)));
        if (candidates.isEmpty()) {
            liveExternalIds = java.util.Set.of();
            liveFeedAt = now; // nothing can be in play: the (empty) picture is current
            return 0;
        }
        java.util.Optional<List<ExternalMatchDto>> feed = footballDataProvider.fetchLiveMatches();
        if (feed.isEmpty()) {
            return 0; // skipped or failed: results sync falls back to the slower rule
        }
        java.util.Set<String> ours = candidates.stream().map(Match::getExternalId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        liveExternalIds = feed.get().stream().map(ExternalMatchDto::getExternalId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        liveFeedAt = now;
        List<ExternalMatchDto> mine = feed.get().stream().filter(m -> ours.contains(m.getExternalId())).toList();
        return mine.isEmpty() ? 0 : matchSyncService.upsertAll(mine);
    }

    /** Not transactional on purpose: provider calls happen outside DB transactions, writes commit per chunk. */
    public int syncPendingResults() {
        predictionService.lockStartedMatches();
        scoreCatchUp();

        Instant now = Instant.now(clock);
        boolean feedFresh = footballDataProvider.supportsLiveFeed()
                && liveFeedAt.isAfter(now.minus(LIVE_FEED_FRESH));
        Duration notBefore = feedFresh ? LIVE_FEED_GRACE : EARLIEST_RESULT_AFTER_KICKOFF;
        List<Match> pending = matchRepository.findByDataProviderAndStatusInAndKickoffAtBeforeOrderByKickoffAtAsc(
                activeProvider.name(),
                List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE, MatchStatus.POSTPONED),
                now.minus(notBefore));
        if (feedFresh) {
            java.util.Set<String> inPlay = liveExternalIds;
            pending = pending.stream().filter(m -> !inPlay.contains(m.getExternalId())).toList(); // still playing
        }
        if (pending.isEmpty()) {
            return 0; // nothing can have finished: no provider call
        }

        if (!footballDataProvider.supportsLookupByIds()) {
            return syncByDateRange(now);
        }
        List<Match> due = pending.stream().filter(m -> isDue(m, now, feedFresh)).toList();
        if (due.isEmpty()) {
            return 0;
        }
        due.forEach(m -> lastChecked.put(m.getId(), now));
        return syncByIds(due);
    }

    private boolean isDue(Match match, Instant now, boolean feedFresh) {
        Instant last = lastChecked.get(match.getId());
        if (match.getKickoffAt().isAfter(now.minus(FAST_CHECK_WINDOW))) {
            // just left the live feed (finished, cancelled...) => ask right away; without a feed, throttle
            return feedFresh || last == null || last.isBefore(now.minus(NO_FEED_RECHECK));
        }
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
