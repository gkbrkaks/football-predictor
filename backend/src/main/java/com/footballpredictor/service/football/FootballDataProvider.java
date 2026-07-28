package com.footballpredictor.service.football;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FootballDataProvider {
    List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to);

    List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to);

    Optional<ExternalMatchResultDto> fetchMatchResult(String externalId);
}
