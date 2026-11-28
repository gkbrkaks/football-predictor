package com.footballpredictor.service.odds;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.response.MlOddsSummaryResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.MatchOdds;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.repository.MatchOddsRepository;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.MlOddsExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Provider-agnostic access to the odds stored for a match (table {@code match_odds}).
 * The single source of truth for odds shown to users and for odds accepted on coupons.
 * Rows written before V17 are still readable from the legacy {@code odds_json} column.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MatchOddsStore {

    private final ObjectMapper objectMapper;
    private final MatchRepository matchRepository;
    private final MatchOddsRepository matchOddsRepository;
    private final Clock clock;

    /** Cheap check (no query): odds are persisted together with {@code oddsFetchedAt}. */
    public boolean hasOdds(Match match) {
        return match.getOddsFetchedAt() != null || hasLegacyJson(match);
    }

    @Transactional(readOnly = true)
    public List<OddsMarketGroupResponse> readMarkets(Match match) {
        if (match.getId() == null) {
            return List.of();
        }
        List<MatchOdds> rows = matchOddsRepository.findByMatchIdOrderBySortOrderAsc(match.getId());
        return rows.isEmpty() ? readLegacy(match) : readMarketsFrom(rows);
    }

    @Transactional(readOnly = true)
    public Optional<OddsOptionResponse> findOption(Match match, String selectionKey) {
        if (selectionKey == null || selectionKey.isBlank() || match.getId() == null) {
            return Optional.empty();
        }
        Optional<OddsOptionResponse> row = matchOddsRepository
                .findByMatchIdAndSelectionKey(match.getId(), selectionKey)
                .map(MatchOddsStore::toResponse);
        if (row.isPresent()) {
            return row;
        }
        return readLegacy(match).stream()
                .filter(group -> group.getOptions() != null)
                .flatMap(group -> group.getOptions().stream())
                .filter(option -> Objects.equals(option.getKey(), selectionKey))
                .findFirst();
    }

    public MlOddsSummaryResponse readMlOdds(Match match) {
        if (match.getMlOddsJson() != null && !match.getMlOddsJson().isBlank()) {
            try {
                return objectMapper.readValue(match.getMlOddsJson(), MlOddsSummaryResponse.class);
            } catch (Exception e) {
                log.warn("Invalid ml_odds_json for match {}: {}", match.getId(), e.getMessage());
            }
        }
        return MlOddsExtractor.extract(readMarkets(match));
    }

    /**
     * Replaces the match's odds with {@code markets}: changed prices keep the old price in
     * {@code previous_odds}, selections no longer offered are removed.
     */
    @Transactional
    public void persist(Match match, List<OddsMarketGroupResponse> markets) {
        Instant now = Instant.now(clock);
        Map<String, MatchOdds> existing = matchOddsRepository.findByMatchIdOrderBySortOrderAsc(match.getId())
                .stream().collect(Collectors.toMap(MatchOdds::getSelectionKey, Function.identity(), (a, b) -> a));

        Match matchRef = matchRepository.getReferenceById(match.getId()); // match may be detached
        Set<String> keep = new HashSet<>();
        List<MatchOdds> toSave = new ArrayList<>();
        int order = 0;
        for (OddsMarketGroupResponse group : markets) {
            if (group.getOptions() == null) {
                continue;
            }
            for (OddsOptionResponse option : group.getOptions()) {
                if (option.getKey() == null || option.getOdds() == null || !keep.add(option.getKey())) {
                    continue;
                }
                MatchOdds row = existing.get(option.getKey());
                if (row == null) {
                    row = MatchOdds.builder().match(matchRef).selectionKey(option.getKey()).build();
                } else if (row.getOdds().compareTo(option.getOdds()) != 0) {
                    row.setPreviousOdds(row.getOdds());
                }
                row.setBookmaker(option.getBookmaker());
                row.setMarketName(option.getMarketName() != null ? option.getMarketName() : group.getMarketName());
                row.setMarketType(MarketType.classify(row.getMarketName()));
                row.setOutcome(option.getOutcome());
                row.setLineValue(option.getLineValue());
                row.setLabel(option.getLabel());
                row.setPick(option.getPick());
                row.setOdds(option.getOdds());
                row.setSortOrder(order++);
                row.setFetchedAt(now);
                toSave.add(row);
            }
        }
        List<MatchOdds> removed = existing.values().stream()
                .filter(row -> !keep.contains(row.getSelectionKey()))
                .toList();
        matchOddsRepository.deleteAll(removed);
        matchOddsRepository.saveAll(toSave);

        String ml = null;
        try {
            List<OddsMarketGroupResponse> current = toSave.isEmpty() ? List.of() : readMarketsFrom(toSave);
            ml = objectMapper.writeValueAsString(MlOddsExtractor.extract(current));
        } catch (Exception e) {
            log.warn("Could not serialise ML odds for match {}: {}", match.getId(), e.getMessage());
        }
        matchRepository.updateOddsSummary(match.getId(), ml, now);
        match.setMlOddsJson(ml);
        match.setOddsFetchedAt(now);
        match.setOddsJson(null);
    }

    private static List<OddsMarketGroupResponse> readMarketsFrom(List<MatchOdds> rows) {
        Map<String, List<OddsOptionResponse>> grouped = new LinkedHashMap<>();
        for (MatchOdds row : rows) {
            grouped.computeIfAbsent(row.getMarketName(), k -> new ArrayList<>()).add(toResponse(row));
        }
        return grouped.entrySet().stream()
                .map(e -> OddsMarketGroupResponse.builder().marketName(e.getKey()).options(e.getValue()).build())
                .toList();
    }

    private static OddsOptionResponse toResponse(MatchOdds row) {
        return OddsOptionResponse.builder()
                .key(row.getSelectionKey())
                .bookmaker(row.getBookmaker())
                .marketName(row.getMarketName())
                .label(row.getLabel())
                .outcome(row.getOutcome())
                .lineValue(row.getLineValue())
                .odds(row.getOdds())
                .pick(row.getPick())
                .previousOdds(row.getPreviousOdds())
                .build();
    }

    private boolean hasLegacyJson(Match match) {
        return match.getOddsJson() != null && !match.getOddsJson().isBlank();
    }

    private List<OddsMarketGroupResponse> readLegacy(Match match) {
        if (!hasLegacyJson(match)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(match.getOddsJson(), new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Invalid legacy odds_json for match {}: {}", match.getId(), e.getMessage());
            return List.of();
        }
    }
}
