package com.footballpredictor.service.football;

import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.service.football.footballdata.FdMatch;
import com.footballpredictor.service.football.footballdata.FdScoreDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "football.data.provider", havingValue = "football-data")
@RequiredArgsConstructor
@Slf4j
public class FootballDataOrgProvider implements FootballDataProvider {

    private final FootballDataOrgClient client;

    @Override
    public List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to) {
        List<ExternalMatchDto> matches = client.fetchAllMatches().stream()
                .map(this::toExternalMatch)
                .flatMap(Optional::stream)
                .toList();

        log.info("Synced {} matches from GET /v4/matches", matches.size());
        return matches;
    }

    @Override
    public List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to) {
        return client.fetchAllMatches().stream()
                .filter(m -> "FINISHED".equalsIgnoreCase(m.getStatus()))
                .map(this::toExternalResult)
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    public Optional<ExternalMatchResultDto> fetchMatchResult(String externalId) {
        return client.fetchMatchById(externalId)
                .flatMap(fd -> {
                    if (!"FINISHED".equalsIgnoreCase(fd.getStatus())) {
                        return Optional.empty();
                    }
                    return toExternalResult(fd);
                });
    }

    private Optional<ExternalMatchDto> toExternalMatch(FdMatch match) {
        if (match.getId() == null) {
            return Optional.empty();
        }
        Optional<Instant> kickoff = parseKickoff(match);
        if (kickoff.isEmpty()) {
            return Optional.empty();
        }

        String home = teamName(match.getHomeTeam());
        String away = teamName(match.getAwayTeam());
        if (home.isBlank() || away.isBlank()) {
            return Optional.empty();
        }

        ExternalMatchDto.ExternalMatchDtoBuilder builder = ExternalMatchDto.builder()
                .externalId(String.valueOf(match.getId()))
                .homeTeam(home)
                .awayTeam(away)
                .kickoffAt(kickoff.get())
                .status(mapStatus(match.getStatus()));

        if (match.getCompetition() != null && match.getCompetition().getId() != null) {
            builder.competitionExternalId(String.valueOf(match.getCompetition().getId()))
                    .competitionName(match.getCompetition().getName())
                    .competitionLogo(match.getCompetition().getEmblem())
                    .competitionCountry(match.getArea() != null ? match.getArea().getName() : null)
                    .competitionFlag(match.getArea() != null ? match.getArea().getFlag() : null);
        }

        if (match.getScore() != null && match.getScore().getFullTime() != null) {
            FdScoreDetail fullTime = match.getScore().getFullTime();
            if (fullTime.getHome() != null && fullTime.getAway() != null) {
                int homeScore = fullTime.getHome();
                int awayScore = fullTime.getAway();
                builder.homeScore(homeScore)
                        .awayScore(awayScore)
                        .result(homeScore > awayScore ? PredictionPick.H
                                : homeScore < awayScore ? PredictionPick.A : PredictionPick.D);
            }
        }

        return Optional.of(builder.build());
    }

    private Optional<ExternalMatchResultDto> toExternalResult(FdMatch match) {
        if (match.getId() == null || match.getScore() == null || match.getScore().getFullTime() == null) {
            return Optional.empty();
        }
        FdScoreDetail fullTime = match.getScore().getFullTime();
        if (fullTime.getHome() == null || fullTime.getAway() == null) {
            return Optional.empty();
        }

        int home = fullTime.getHome();
        int away = fullTime.getAway();
        PredictionPick pick = home > away ? PredictionPick.H : home < away ? PredictionPick.A : PredictionPick.D;

        return Optional.of(ExternalMatchResultDto.builder()
                .externalId(String.valueOf(match.getId()))
                .homeScore(home)
                .awayScore(away)
                .result(pick)
                .build());
    }

    private Optional<Instant> parseKickoff(FdMatch match) {
        if (match.getUtcDate() == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(match.getUtcDate()));
        } catch (DateTimeParseException e) {
            log.warn("Invalid utcDate for match {}: {}", match.getId(), match.getUtcDate());
            return Optional.empty();
        }
    }

    private String teamName(com.footballpredictor.service.football.footballdata.FdTeam team) {
        if (team == null) {
            return "";
        }
        if (team.getShortName() != null && !team.getShortName().isBlank()) {
            return team.getShortName();
        }
        return team.getName() != null ? team.getName() : "";
    }

    private MatchStatus mapStatus(String apiStatus) {
        if (apiStatus == null) {
            return MatchStatus.SCHEDULED;
        }
        return switch (apiStatus.toUpperCase()) {
            case "LIVE", "IN_PLAY", "PAUSED" -> MatchStatus.LIVE;
            case "FINISHED" -> MatchStatus.FINISHED;
            case "POSTPONED", "SUSPENDED", "CANCELLED", "AWARDED" -> MatchStatus.CANCELLED;
            default -> MatchStatus.SCHEDULED;
        };
    }
}
