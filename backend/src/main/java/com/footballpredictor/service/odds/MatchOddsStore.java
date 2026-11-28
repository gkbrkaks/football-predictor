package com.footballpredictor.service.odds;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.response.MlOddsSummaryResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.MlOddsExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Provider-agnostic access to the odds stored for a match.
 * The single source of truth for odds shown to users and for odds accepted on coupons.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MatchOddsStore {

    private final ObjectMapper objectMapper;
    private final MatchRepository matchRepository;

    public boolean hasOdds(Match match) {
        return match.getOddsJson() != null && !match.getOddsJson().isBlank();
    }

    public List<OddsMarketGroupResponse> readMarkets(Match match) {
        if (!hasOdds(match)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(match.getOddsJson(), new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Invalid odds_json for match {}: {}", match.getId(), e.getMessage());
            return List.of();
        }
    }

    public Optional<OddsOptionResponse> findOption(Match match, String selectionKey) {
        if (selectionKey == null || selectionKey.isBlank()) {
            return Optional.empty();
        }
        return readMarkets(match).stream()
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

    public void persist(Match match, List<OddsMarketGroupResponse> markets) {
        try {
            match.setOddsJson(objectMapper.writeValueAsString(markets));
            match.setMlOddsJson(objectMapper.writeValueAsString(MlOddsExtractor.extract(markets)));
            match.setOddsFetchedAt(Instant.now());
            matchRepository.save(match);
        } catch (Exception e) {
            log.warn("Could not persist odds for match {}: {}", match.getId(), e.getMessage());
        }
    }
}
