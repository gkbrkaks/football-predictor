package com.ninetyduel.service.football.apifootball;

import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.PredictionPick;
import com.ninetyduel.service.football.ExternalMatchDto;
import com.ninetyduel.service.football.ExternalMatchResultDto;
import com.ninetyduel.service.football.FootballDataProvider;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.FixtureItem;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Goals;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "football.data.provider", havingValue = "api-football")
@RequiredArgsConstructor
@Slf4j
public class ApiFootballProvider implements FootballDataProvider {

    static final int MAX_IDS_PER_CALL = 20;

    private final ApiFootballClient client;
    private final ApiFootballProperties properties;
    private final Clock clock;

    static final Duration COVERAGE_TTL = Duration.ofHours(12);
    private volatile Set<String> coverageCache;
    private volatile Instant coverageCachedAt;

    @Override
    public List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to) {
        return properties.isAllLeagues() ? fetchAllLeagues(from, to) : fetchConfiguredLeagues(from, to);
    }

    /** "all" mode: one /fixtures?date= request per day, optionally limited to leagues with odds coverage. */
    private List<ExternalMatchDto> fetchAllLeagues(LocalDate from, LocalDate to) {
        Optional<Set<String>> allowed = properties.isOnlyLeaguesWithOdds() ? leaguesWithOdds() : Optional.empty();
        // Priority leagues (e.g. Türkiye Kupası) are always kept: API-Football often reports no odds
        // coverage for cups even though bookmakers price their matches.
        if (allowed.isPresent()) {
            Set<String> withPriority = new HashSet<>(allowed.get());
            withPriority.addAll(properties.displayOrder());
            allowed = Optional.of(withPriority);
        }
        List<ExternalMatchDto> result = new ArrayList<>();
        int skipped = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("date", day.toString());
            params.put("timezone", "UTC");
            for (FixtureItem item : client.fixtures(params)) {
                Optional<ExternalMatchDto> dto = toExternalMatch(item);
                if (dto.isEmpty()) {
                    continue;
                }
                if (allowed.isPresent() && !allowed.get().contains(dto.get().getCompetitionExternalId())) {
                    skipped++;
                    continue;
                }
                result.add(dto.get());
            }
        }
        log.info("API-Football: {} fixtures from all leagues ({} → {}), {} skipped (no odds coverage)",
                result.size(), from, to, skipped);
        return result;
    }

    private List<ExternalMatchDto> fetchConfiguredLeagues(LocalDate from, LocalDate to) {
        int season = properties.resolveSeason(LocalDate.now(clock));
        List<ExternalMatchDto> result = new ArrayList<>();
        for (Long league : properties.leagueIds()) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("league", league);
            params.put("season", season);
            params.put("from", from.toString());
            params.put("to", to.toString());
            params.put("timezone", "UTC");
            client.fixtures(params).stream()
                    .map(ApiFootballProvider::toExternalMatch)
                    .flatMap(Optional::stream)
                    .forEach(result::add);
        }
        log.info("API-Football: {} fixtures for leagues {} season {} ({} → {})",
                result.size(), properties.leagueIds(), season, from, to);
        return result;
    }

    /**
     * Ids of leagues whose current season has odds coverage, cached for {@link #COVERAGE_TTL}.
     * Empty optional (= no filtering) if the list could not be loaded, so fixtures are never lost.
     */
    Optional<Set<String>> leaguesWithOdds() {
        Instant now = Instant.now(clock);
        if (coverageCache != null && coverageCachedAt != null && coverageCachedAt.plus(COVERAGE_TTL).isAfter(now)) {
            return Optional.of(coverageCache);
        }
        List<ApiFootballDtos.LeagueItem> leagues = client.leagues(Map.of("current", "true"));
        if (leagues.isEmpty()) {
            return Optional.ofNullable(coverageCache);
        }
        Set<String> ids = new HashSet<>();
        for (ApiFootballDtos.LeagueItem item : leagues) {
            if (item.league() == null || item.league().id() == null || item.seasons() == null) {
                continue;
            }
            boolean odds = item.seasons().stream()
                    .anyMatch(season -> Boolean.TRUE.equals(season.current())
                            && season.coverage() != null && Boolean.TRUE.equals(season.coverage().odds()));
            if (odds) {
                ids.add(String.valueOf(item.league().id()));
            }
        }
        coverageCache = ids;
        coverageCachedAt = now;
        log.info("API-Football: {} of {} current leagues have odds coverage", ids.size(), leagues.size());
        return Optional.of(ids);
    }

    @Override
    public List<ExternalMatchResultDto> fetchFinishedMatches(LocalDate from, LocalDate to) {
        // Not used by results sync (supportsLookupByIds), kept for completeness.
        return fetchUpcomingMatches(from, to).stream()
                .filter(m -> m.getStatus() == MatchStatus.FINISHED && m.getHomeScore() != null)
                .map(ApiFootballProvider::toResult)
                .toList();
    }

    @Override
    public Optional<ExternalMatchResultDto> fetchMatchResult(String externalId) {
        return fetchMatchesByIds(List.of(externalId)).stream()
                .filter(m -> m.getStatus() == MatchStatus.FINISHED && m.getHomeScore() != null)
                .map(ApiFootballProvider::toResult)
                .findFirst();
    }

    @Override
    public boolean supportsLookupByIds() {
        return true;
    }

    @Override
    public List<ExternalMatchDto> fetchMatchesByIds(List<String> externalIds) {
        List<ExternalMatchDto> result = new ArrayList<>();
        for (int i = 0; i < externalIds.size(); i += MAX_IDS_PER_CALL) {
            List<String> chunk = externalIds.subList(i, Math.min(externalIds.size(), i + MAX_IDS_PER_CALL));
            Map<String, Object> params = new LinkedHashMap<>();
            if (chunk.size() == 1) {
                params.put("id", chunk.get(0));
            } else {
                params.put("ids", String.join("-", chunk));
            }
            params.put("timezone", "UTC");
            client.fixtures(params).stream()
                    .map(ApiFootballProvider::toExternalMatch)
                    .flatMap(Optional::stream)
                    .forEach(result::add);
        }
        return result;
    }

    @Override
    public boolean supportsLiveFeed() {
        return true;
    }

    @Override
    public Optional<List<ExternalMatchDto>> fetchLiveMatches() {
        return client.liveFixtures().map(items -> items.stream()
                .map(ApiFootballProvider::toExternalMatch)
                .flatMap(Optional::stream)
                .toList());
    }

    // ---- mapping ----

    static Optional<ExternalMatchDto> toExternalMatch(FixtureItem item) {
        if (item == null || item.fixture() == null || item.fixture().id() == null
                || item.teams() == null || item.teams().home() == null || item.teams().away() == null) {
            return Optional.empty();
        }
        OffsetDateTime kickoff;
        try {
            kickoff = OffsetDateTime.parse(item.fixture().date());
        } catch (DateTimeParseException | NullPointerException e) {
            log.warn("API-Football fixture {} has invalid date {}", item.fixture().id(), item.fixture().date());
            return Optional.empty();
        }

        String statusCode = item.fixture().status() != null ? item.fixture().status().shortCode() : null;
        MatchStatus status = mapStatus(statusCode);

        ExternalMatchDto.ExternalMatchDtoBuilder builder = ExternalMatchDto.builder()
                .externalId(String.valueOf(item.fixture().id()))
                .homeTeam(item.teams().home().name())
                .awayTeam(item.teams().away().name())
                .homeLogo(item.teams().home().logo())
                .awayLogo(item.teams().away().logo())
                .kickoffAt(kickoff.toInstant())
                .status(status);

        if (item.league() != null && item.league().id() != null) {
            builder.competitionExternalId(String.valueOf(item.league().id()))
                    .competitionName(item.league().name())
                    .competitionCountry(item.league().country())
                    .competitionSeason(item.league().season())
                    .competitionLogo(item.league().logo())
                    .competitionFlag(item.league().flag());
        }

        if (status == MatchStatus.LIVE) {
            // running score for display only: no result, so nothing is settled on it
            if (item.goals() != null && item.goals().home() != null && item.goals().away() != null) {
                builder.homeScore(item.goals().home()).awayScore(item.goals().away());
            }
            Goals halftime = item.score() != null ? item.score().halftime() : null;
            if (halftime != null && halftime.home() != null && halftime.away() != null) {
                builder.htHomeScore(halftime.home()).htAwayScore(halftime.away());
            }
        }
        if (status == MatchStatus.FINISHED) {
            regularTimeScore(item, statusCode).ifPresent(score -> builder
                    .homeScore(score.home())
                    .awayScore(score.away())
                    .result(pick(score.home(), score.away())));
            Goals halftime = item.score() != null ? item.score().halftime() : null;
            if (halftime != null && halftime.home() != null && halftime.away() != null) {
                builder.htHomeScore(halftime.home()).htAwayScore(halftime.away());
            }
            if (regularTimeScore(item, statusCode).isEmpty()) {
                log.warn("API-Football fixture {} is {} but has no score", item.fixture().id(), statusCode);
                builder.status(MatchStatus.LIVE); // wait for the score instead of settling without one
            }
        }
        return Optional.of(builder.build());
    }

    /**
     * Bets are settled on regular time (90 min + stoppage). For AET/PEN the "fulltime" score
     * is the score after 90 minutes; extra time and penalties are reported separately.
     */
    static Optional<Goals> regularTimeScore(FixtureItem item, String statusCode) {
        Goals fulltime = item.score() != null ? item.score().fulltime() : null;
        if (fulltime != null && fulltime.home() != null && fulltime.away() != null) {
            return Optional.of(fulltime);
        }
        if ("FT".equals(statusCode) && item.goals() != null
                && item.goals().home() != null && item.goals().away() != null) {
            return Optional.of(item.goals());
        }
        return Optional.empty();
    }

    /** https://www.api-football.com/documentation-v3#tag/Fixtures — fixture status short codes. */
    static MatchStatus mapStatus(String code) {
        if (code == null) {
            return MatchStatus.SCHEDULED;
        }
        return switch (code) {
            case "TBD", "NS" -> MatchStatus.SCHEDULED;
            case "1H", "HT", "2H", "ET", "BT", "P", "SUSP", "INT", "LIVE" -> MatchStatus.LIVE;
            case "FT", "AET", "PEN" -> MatchStatus.FINISHED;
            case "PST" -> MatchStatus.POSTPONED;
            case "CANC" -> MatchStatus.CANCELLED;
            // abandoned, technical loss (awarded) and walkover: not decided on the pitch => void
            case "ABD", "AWD", "WO" -> MatchStatus.ABANDONED;
            default -> {
                log.warn("Unknown API-Football status '{}', treating as SCHEDULED", code);
                yield MatchStatus.SCHEDULED;
            }
        };
    }

    private static PredictionPick pick(int home, int away) {
        return home > away ? PredictionPick.H : home < away ? PredictionPick.A : PredictionPick.D;
    }

    private static ExternalMatchResultDto toResult(ExternalMatchDto m) {
        return ExternalMatchResultDto.builder()
                .externalId(m.getExternalId())
                .homeScore(m.getHomeScore())
                .awayScore(m.getAwayScore())
                .result(m.getResult())
                .htHomeScore(m.getHtHomeScore())
                .htAwayScore(m.getHtAwayScore())
                .build();
    }

}
