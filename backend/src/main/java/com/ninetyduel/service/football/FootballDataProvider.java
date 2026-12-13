package com.ninetyduel.service.football;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FootballDataProvider {
    List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to);

    List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to);

    Optional<ExternalMatchResultDto> fetchMatchResult(String externalId);

    /**
     * Providers that can look fixtures up by id in bulk return true; results sync then only asks for
     * the matches that are actually overdue instead of downloading whole date ranges.
     */
    default boolean supportsLookupByIds() {
        return false;
    }

    /** Current state (status + score) of the given fixtures. */
    default List<ExternalMatchDto> fetchMatchesByIds(List<String> externalIds) {
        return List.of();
    }

    /** Providers with a live feed (all fixtures in play, one call) return true. */
    default boolean supportsLiveFeed() {
        return false;
    }

    /** Every fixture in play right now, with its current score; empty when the call was skipped or failed. */
    default Optional<List<ExternalMatchDto>> fetchLiveMatches() {
        return Optional.empty();
    }
}
