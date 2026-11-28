package com.footballpredictor.service.football.apifootball;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/** Response shapes of API-Football v3 (only the fields we use). */
public final class ApiFootballDtos {

    private ApiFootballDtos() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Envelope<T>(JsonNode errors, Integer results, Paging paging, List<T> response) {
        public boolean hasErrors() {
            return errors != null && !errors.isNull() && !errors.isEmpty();
        }

        public List<T> items() {
            return response != null ? response : List.of();
        }

        public int totalPages() {
            return paging != null && paging.total() > 0 ? paging.total() : 1;
        }

        public static <T> Envelope<T> empty() {
            return new Envelope<>(null, 0, new Paging(1, 1), List.of());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Paging(int current, int total) {}

    // ---- /fixtures ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FixtureItem(Fixture fixture, League league, Teams teams, Goals goals, Score score) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Fixture(Long id, String date, Status status) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Status(@JsonProperty("long") String longName, @JsonProperty("short") String shortCode, Integer elapsed) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record League(Long id, String name, String country, String logo, String flag, Integer season, String round) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Teams(Team home, Team away) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Team(Long id, String name, String logo) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Goals(Integer home, Integer away) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Score(Goals halftime, Goals fulltime, Goals extratime, Goals penalty) {}

    // ---- /leagues ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LeagueItem(League league, Country country, List<Season> seasons) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Country(String name, String code, String flag) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Season(Integer year, Boolean current, Coverage coverage) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Coverage(Boolean odds) {}

    // ---- /odds ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OddsItem(FixtureRef fixture, League league, String update, List<Bookmaker> bookmakers) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FixtureRef(Long id, String date) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Bookmaker(Long id, String name, List<Bet> bets) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Bet(Long id, String name, List<BetValue> values) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BetValue(String value, String odd) {}
}
