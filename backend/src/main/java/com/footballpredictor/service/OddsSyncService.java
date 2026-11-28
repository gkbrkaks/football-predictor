package com.footballpredictor.service;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.odds.MatchOddsStore;
import com.footballpredictor.service.odds.OddsProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Provider-agnostic odds refresh. Works with whichever {@link OddsProvider} is active (if any). */
@Service
@Slf4j
public class OddsSyncService {

    private final MatchRepository matchRepository;
    private final MatchOddsStore matchOddsStore;
    private final Optional<OddsProvider> oddsProvider;
    private final Clock clock;
    private final Duration window;
    private final Duration refreshAfter;
    private final Duration refreshAfterSoon;
    private final Duration soonWindow;
    private final Duration retryCooldown;
    private final int onDemandLimit;
    private final com.footballpredictor.config.ActiveDataProvider activeProvider;

    /** Last attempt per match, so missing odds do not trigger a provider call on every request. */
    private final Map<Long, Instant> lastAttempt = new ConcurrentHashMap<>();

    public OddsSyncService(MatchRepository matchRepository,
                           MatchOddsStore matchOddsStore,
                           Optional<OddsProvider> oddsProvider,
                           Clock clock,
                           com.footballpredictor.config.ActiveDataProvider activeProvider,
                           @Value("${football.odds.window-hours:72}") long windowHours,
                           @Value("${football.odds.refresh-after-minutes:180}") long refreshAfterMinutes,
                           @Value("${football.odds.refresh-after-minutes-soon:60}") long refreshAfterSoonMinutes,
                           @Value("${football.odds.soon-window-hours:24}") long soonWindowHours,
                           @Value("${football.odds.retry-cooldown-minutes:30}") long retryCooldownMinutes,
                           @Value("${football.odds.on-demand-limit:200}") int onDemandLimit) {
        this.matchRepository = matchRepository;
        this.matchOddsStore = matchOddsStore;
        this.oddsProvider = oddsProvider;
        this.clock = clock;
        this.window = Duration.ofHours(windowHours);
        this.refreshAfter = Duration.ofMinutes(refreshAfterMinutes);
        this.refreshAfterSoon = Duration.ofMinutes(refreshAfterSoonMinutes);
        this.soonWindow = Duration.ofHours(soonWindowHours);
        this.retryCooldown = Duration.ofMinutes(retryCooldownMinutes);
        this.onDemandLimit = onDemandLimit;
        this.activeProvider = activeProvider;
    }

    public boolean isEnabled() {
        return oddsProvider.map(OddsProvider::isConfigured).orElse(false);
    }

    /**
     * Refreshes missing odds first, then stale ones, for upcoming matches inside the window.
     * Not transactional: provider calls run outside DB transactions and every match's odds are
     * committed as soon as they arrive, so the match list shows them immediately.
     */
    public int syncOddsBatch() {
        if (!isEnabled()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        List<Match> due = upcoming(now).stream()
                .filter(m -> needsRefresh(m, now) && !inCooldown(m, now))
                .sorted(Comparator.comparing((Match m) -> matchOddsStore.hasOdds(m))
                        .thenComparing(Match::getKickoffAt))
                .toList();
        if (due.isEmpty()) {
            return 0;
        }

        int batchSize = oddsProvider.get().batchSize();
        int saved = 0;
        for (int i = 0; i < due.size(); i += batchSize) {
            saved += fetchAndStore(due.subList(i, Math.min(due.size(), i + batchSize)), now);
        }
        log.info("Odds sync: saved {} / {} due matches", saved, due.size());
        return saved;
    }

    @Async
    public void scheduleOddsFetch(Long matchId) {
        matchRepository.findById(matchId).ifPresent(this::fetchAndPersistOdds);
    }

    @Async
    public void syncMissingForMatchIds(List<Long> matchIds) {
        if (!isEnabled() || matchIds == null || matchIds.isEmpty()) {
            return;
        }
        Instant now = Instant.now(clock);
        List<Match> matches = matchRepository.findAllById(matchIds).stream()
                .filter(m -> hasExternalId(m) && !matchOddsStore.hasOdds(m) && !inCooldown(m, now))
                .limit(onDemandLimit)
                .toList();
        int batchSize = oddsProvider.get().batchSize();
        for (int i = 0; i < matches.size(); i += batchSize) {
            fetchAndStore(matches.subList(i, Math.min(matches.size(), i + batchSize)), now);
        }
    }

    /** Returns stored odds, refreshing them from the provider when missing or stale. */
    public List<OddsMarketGroupResponse> fetchAndPersistOdds(Match match) {
        List<OddsMarketGroupResponse> existing = matchOddsStore.readMarkets(match);
        Instant now = Instant.now(clock);
        if (!isEnabled() || !hasExternalId(match) || !needsRefresh(match, now) || inCooldown(match, now)) {
            return existing;
        }
        fetchAndStore(List.of(match), now);
        List<OddsMarketGroupResponse> refreshed = matchOddsStore.readMarkets(match);
        return refreshed.isEmpty() ? existing : refreshed;
    }

    private int fetchAndStore(List<Match> matches, Instant now) {
        matches.forEach(m -> lastAttempt.put(m.getId(), now));
        Map<String, List<OddsMarketGroupResponse>> odds;
        try {
            odds = oddsProvider.get().fetchOdds(matches);
        } catch (Exception e) {
            log.warn("Odds provider failed for {} matches: {}", matches.size(), e.getMessage());
            return 0;
        }
        int saved = 0;
        for (Match match : matches) {
            List<OddsMarketGroupResponse> markets = odds.get(match.getExternalId());
            if (markets != null && !markets.isEmpty()) {
                matchOddsStore.persist(match, markets);
                saved++;
            }
        }
        return saved;
    }

    private List<Match> upcoming(Instant now) {
        return matchRepository.findByDataProviderAndStatusInAndKickoffAtBetweenOrderByKickoffAtAsc(
                        activeProvider.name(), List.of(MatchStatus.SCHEDULED), now, now.plus(window))
                .stream().filter(OddsSyncService::hasExternalId).toList();
    }

    /** Odds of matches kicking off soon are refreshed more often. */
    private boolean needsRefresh(Match match, Instant now) {
        if (!matchOddsStore.hasOdds(match) || match.getOddsFetchedAt() == null) {
            return true;
        }
        Duration maxAge = match.getKickoffAt().isBefore(now.plus(soonWindow)) ? refreshAfterSoon : refreshAfter;
        return match.getOddsFetchedAt().isBefore(now.minus(maxAge));
    }

    private boolean inCooldown(Match match, Instant now) {
        Instant last = lastAttempt.get(match.getId());
        return last != null && last.isAfter(now.minus(retryCooldown));
    }

    private static boolean hasExternalId(Match match) {
        return match.getExternalId() != null && !match.getExternalId().isBlank();
    }
}
