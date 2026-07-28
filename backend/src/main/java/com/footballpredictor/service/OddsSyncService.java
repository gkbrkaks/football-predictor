package com.footballpredictor.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.response.MlOddsSummaryResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.service.football.MlOddsExtractor;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.OddsApiClient;
import com.footballpredictor.service.football.OddsOptionParser;
import com.footballpredictor.service.football.oddsapi.OddsEventOdds;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@Slf4j
public class OddsSyncService {

    private static final int BATCH_SIZE = 10;
    private static final int PRIORITY_HOURS = 72;

    private final MatchRepository matchRepository;
    private final OddsApiClient oddsApiClient;
    private final OddsOptionParser oddsOptionParser;
    private final ObjectMapper objectMapper;

    private int batchOffset = 0;

    @Transactional
    public int syncOddsBatch() {
        if (!oddsApiClient.isConfigured()) {
            log.warn("Odds sync skipped — ODDS_API_KEY not configured");
            return 0;
        }

        List<Match> listable = listableMatches();
        if (listable.isEmpty()) {
            log.info("Odds sync: no listable matches");
            return 0;
        }

        List<Match> batch = selectBatch(listable);
        int saved = syncOddsForMatches(batch);
        log.info("Odds sync: saved {} / {} matches", saved, batch.size());
        return saved;
    }

    @Async
    public void scheduleOddsFetch(Long matchId) {
        matchRepository.findById(matchId).ifPresent(this::fetchAndPersistOdds);
    }

    @Async
    public void syncMissingForMatchIds(List<Long> matchIds) {
        if (!oddsApiClient.isConfigured() || matchIds == null || matchIds.isEmpty()) {
            return;
        }

        List<Match> matches = matchRepository.findAllById(matchIds).stream()
                .filter(m -> m.getExternalId() != null && !m.getExternalId().isBlank())
                .filter(m -> m.getOddsJson() == null || m.getOddsJson().isBlank())
                .limit(BATCH_SIZE)
                .toList();

        if (matches.isEmpty()) {
            return;
        }

        int saved = syncOddsForMatches(matches);
        log.info("On-demand list sync: saved {} / {} matches", saved, matches.size());
    }

    @Transactional
    public List<OddsMarketGroupResponse> fetchAndPersistOdds(Match match) {
        if (!oddsApiClient.isConfigured()) {
            return List.of();
        }
        if (match.getExternalId() == null || match.getExternalId().isBlank()) {
            return List.of();
        }

        List<OddsMarketGroupResponse> existing = readMarkets(match);
        if (!existing.isEmpty()) {
            return existing;
        }

        Optional<OddsEventOdds> odds = oddsApiClient.fetchOdds(match.getExternalId());
        if (odds.isEmpty()) {
            log.warn("No odds returned from API for match {} (eventId={})", match.getId(), match.getExternalId());
            return List.of();
        }

        List<OddsMarketGroupResponse> markets = oddsOptionParser.parse(odds.get());
        persistOdds(match, markets);
        log.info("On-demand odds saved for match {} ({} markets)", match.getId(), markets.size());
        return markets;
    }

    private List<Match> listableMatches() {
        Instant cutoff = Instant.now().plus(PRIORITY_HOURS, ChronoUnit.HOURS);
        return matchRepository.findByStatusIn(List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE))
                .stream()
                .filter(m -> m.getExternalId() != null && !m.getExternalId().isBlank())
                .filter(m -> !m.getKickoffAt().isAfter(cutoff))
                .sorted(Comparator.comparing(Match::getKickoffAt))
                .toList();
    }

    private List<Match> selectBatch(List<Match> listable) {
        Instant staleBefore = Instant.now().minus(5, ChronoUnit.MINUTES);

        List<Match> missingOdds = listable.stream()
                .filter(m -> m.getOddsJson() == null || m.getOddsJson().isBlank())
                .limit(BATCH_SIZE)
                .toList();
        if (!missingOdds.isEmpty()) {
            return missingOdds;
        }

        List<Match> stale = listable.stream()
                .filter(m -> m.getOddsFetchedAt() == null || m.getOddsFetchedAt().isBefore(staleBefore))
                .limit(BATCH_SIZE)
                .toList();
        if (!stale.isEmpty()) {
            return stale;
        }

        int start = batchOffset % listable.size();
        batchOffset = (batchOffset + BATCH_SIZE) % listable.size();

        List<Match> batch = new ArrayList<>(BATCH_SIZE);
        for (int i = 0; i < BATCH_SIZE && i < listable.size(); i++) {
            batch.add(listable.get((start + i) % listable.size()));
        }
        return batch;
    }

    MlOddsSummaryResponse readMlOdds(Match match) {
        if (match.getMlOddsJson() != null && !match.getMlOddsJson().isBlank()) {
            try {
                return objectMapper.readValue(match.getMlOddsJson(), MlOddsSummaryResponse.class);
            } catch (Exception e) {
                log.warn("Invalid ml_odds_json for match {}: {}", match.getId(), e.getMessage());
            }
        }
        return MlOddsExtractor.extract(readMarkets(match));
    }

    void persistOdds(Match match, List<OddsMarketGroupResponse> markets) {
        try {
            match.setOddsJson(objectMapper.writeValueAsString(markets));
            MlOddsSummaryResponse ml = MlOddsExtractor.extract(markets);
            match.setMlOddsJson(objectMapper.writeValueAsString(ml));
            match.setOddsFetchedAt(Instant.now());
            matchRepository.save(match);
        } catch (Exception e) {
            log.warn("Could not persist odds for match {}: {}", match.getId(), e.getMessage());
        }
    }

    List<OddsMarketGroupResponse> readMarkets(Match match) {
        if (match.getOddsJson() == null || match.getOddsJson().isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(
                    match.getOddsJson(),
                    new TypeReference<List<OddsMarketGroupResponse>>() {}
            );
        } catch (Exception e) {
            log.warn("Invalid odds_json for match {}: {}", match.getId(), e.getMessage());
            return List.of();
        }
    }

    private int syncOddsForMatches(List<Match> batch) {
        if (batch.isEmpty()) {
            return 0;
        }

        List<String> eventIds = batch.stream().map(Match::getExternalId).toList();
        Map<String, Match> matchByEventId = batch.stream()
                .collect(Collectors.toMap(Match::getExternalId, m -> m, (a, b) -> a));

        List<OddsEventOdds> oddsList = oddsApiClient.fetchOddsMulti(eventIds);
        int saved = 0;

        for (OddsEventOdds odds : oddsList) {
            if (odds.getId() == null) {
                continue;
            }
            Match match = matchByEventId.get(String.valueOf(odds.getId()));
            if (match == null) {
                continue;
            }
            List<OddsMarketGroupResponse> markets = oddsOptionParser.parse(odds);
            persistOdds(match, markets);
            saved++;
        }

        return saved;
    }
}
