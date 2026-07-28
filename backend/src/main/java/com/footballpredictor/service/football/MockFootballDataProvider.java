package com.footballpredictor.service.football;

import com.footballpredictor.enums.PredictionPick;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "football.data.provider", havingValue = "mock")
public class MockFootballDataProvider implements FootballDataProvider {

    private static final Map<String, ExternalMatchResultDto> RESULTS = Map.of(
            "mock-001", result("mock-001", 2, 1, PredictionPick.H),
            "mock-002", result("mock-002", 1, 1, PredictionPick.D),
            "mock-003", result("mock-003", 0, 2, PredictionPick.A),
            "mock-004", result("mock-004", 2, 1, PredictionPick.H),
            "mock-005", result("mock-005", 3, 2, PredictionPick.H)
    );

    @Override
    public List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to) {
        return List.of(
                ExternalMatchDto.builder()
                        .externalId("mock-ext-001")
                        .homeTeam("Arsenal")
                        .awayTeam("Chelsea")
                        .kickoffAt(from.plusDays(1).atTime(20, 0).toInstant(ZoneOffset.UTC))
                        .build(),
                ExternalMatchDto.builder()
                        .externalId("mock-ext-002")
                        .homeTeam("Inter")
                        .awayTeam("AC Milan")
                        .kickoffAt(from.plusDays(2).atTime(18, 45).toInstant(ZoneOffset.UTC))
                        .build()
        );
    }

    @Override
    public List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to) {
        return RESULTS.values().stream().toList();
    }

    @Override
    public Optional<ExternalMatchResultDto> fetchMatchResult(String externalId) {
        return Optional.ofNullable(RESULTS.get(externalId));
    }

    private static ExternalMatchResultDto result(String id, int home, int away, PredictionPick pick) {
        return ExternalMatchResultDto.builder()
                .externalId(id)
                .homeScore(home)
                .awayScore(away)
                .result(pick)
                .build();
    }
}
