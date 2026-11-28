package com.footballpredictor.service.football;

import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.service.football.oddsapi.OddsEvent;
import com.footballpredictor.service.football.oddsapi.OddsPeriodScore;
import com.footballpredictor.service.football.oddsapi.OddsScores;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@RequiredArgsConstructor
@Slf4j
public class OddsApiProvider implements FootballDataProvider {

    private static final Set<String> LISTABLE_STATUSES = Set.of("pending", "live", "postponed", "cancelled", "canceled", "abandoned");

    private final OddsApiClient client;

    @Override
    public List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to) {
        List<ExternalMatchDto> matches = client.fetchEvents().stream()
                .filter(this::isListable)
                .map(this::toExternalMatch)
                .flatMap(Optional::stream)
                .toList();

        log.info("Mapped {} listable events from Odds-API.io /events", matches.size());
        return matches;
    }

    @Override
    public List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to) {
        return client.fetchSettledEvents().stream()
                .map(this::toExternalResult)
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    public Optional<ExternalMatchResultDto> fetchMatchResult(String externalId) {
        return client.fetchEventById(externalId)
                .filter(e -> "settled".equalsIgnoreCase(e.getStatus()))
                .flatMap(this::toExternalResult);
    }

    private boolean isListable(OddsEvent event) {
        return event.getStatus() != null
                && LISTABLE_STATUSES.contains(event.getStatus().toLowerCase());
    }

    private Optional<ExternalMatchDto> toExternalMatch(OddsEvent event) {
        if (event.getId() == null) {
            return Optional.empty();
        }
        Optional<Instant> kickoff = parseDate(event.getDate());
        if (kickoff.isEmpty()) {
            return Optional.empty();
        }
        if (event.getHome() == null || event.getHome().isBlank()
                || event.getAway() == null || event.getAway().isBlank()) {
            return Optional.empty();
        }

        ExternalMatchDto.ExternalMatchDtoBuilder builder = ExternalMatchDto.builder()
                .externalId(String.valueOf(event.getId()))
                .homeTeam(event.getHome())
                .awayTeam(event.getAway())
                .kickoffAt(kickoff.get())
                .status(mapStatus(event.getStatus()));

        applyLeague(event.getLeague(), builder);

        extractScore(event.getScores()).ifPresent(score -> builder
                .homeScore(score.home())
                .awayScore(score.away())
                .result(score.pick()));

        return Optional.of(builder.build());
    }

    /** Maps the event's league; "Country - League" names are split into country and league. */
    static void applyLeague(com.fasterxml.jackson.databind.JsonNode league, ExternalMatchDto.ExternalMatchDtoBuilder builder) {
        if (league == null || league.isNull()) {
            return;
        }
        String name = league.isTextual() ? league.asText() : league.path("name").asText(null);
        if (name == null || name.isBlank()) {
            return;
        }
        String slug = league.isObject() ? league.path("slug").asText(null) : null;
        String country = null;
        String leagueName = name.trim();
        int sep = leagueName.indexOf(" - ");
        if (sep > 0) {
            country = leagueName.substring(0, sep).trim();
            leagueName = leagueName.substring(sep + 3).trim();
        }
        builder.competitionExternalId(slug != null && !slug.isBlank() ? slug : name.trim())
                .competitionName(leagueName)
                .competitionCountry(country);
    }

    private Optional<ExternalMatchResultDto> toExternalResult(OddsEvent event) {
        if (event.getId() == null) {
            return Optional.empty();
        }
        return extractScore(event.getScores())
                .map(score -> ExternalMatchResultDto.builder()
                        .externalId(String.valueOf(event.getId()))
                        .homeScore(score.home())
                        .awayScore(score.away())
                        .result(score.pick())
                        .build());
    }

    private Optional<ScorePair> extractScore(OddsScores scores) {
        if (scores == null) {
            return Optional.empty();
        }

        if (scores.getPeriods() != null) {
            OddsPeriodScore ft = scores.getPeriods().get("ft");
            if (ft != null && ft.getHome() != null && ft.getAway() != null) {
                return Optional.of(toScorePair(ft.getHome(), ft.getAway()));
            }
        }

        if (scores.getHome() != null && scores.getAway() != null) {
            return Optional.of(toScorePair(scores.getHome(), scores.getAway()));
        }

        return Optional.empty();
    }

    private ScorePair toScorePair(int home, int away) {
        PredictionPick pick = home > away ? PredictionPick.H : home < away ? PredictionPick.A : PredictionPick.D;
        return new ScorePair(home, away, pick);
    }

    private Optional<Instant> parseDate(String date) {
        if (date == null || date.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(date));
        } catch (DateTimeParseException e) {
            log.warn("Invalid event date: {}", date);
            return Optional.empty();
        }
    }

    private MatchStatus mapStatus(String apiStatus) {
        if (apiStatus == null) {
            return MatchStatus.SCHEDULED;
        }
        return switch (apiStatus.toLowerCase()) {
            case "live" -> MatchStatus.LIVE;
            case "settled" -> MatchStatus.FINISHED;
            case "cancelled", "canceled" -> MatchStatus.CANCELLED;
            case "postponed" -> MatchStatus.POSTPONED;
            case "abandoned" -> MatchStatus.ABANDONED;
            default -> MatchStatus.SCHEDULED;
        };
    }

    private record ScorePair(int home, int away, PredictionPick pick) {}
}
