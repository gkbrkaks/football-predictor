package com.ninetyduel.service.football.apifootball;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "football.data.api-football")
public class ApiFootballProperties {
    private String baseUrl = "https://v3.football.api-sports.io";
    private String apiKey = "";
    /**
     * League ids to follow (e.g. 203 = Süper Lig, 39 = Premier League), or {@code all} for every league.
     * In "all" mode fixtures are fetched per day (/fixtures?date=), one request per day.
     */
    private List<String> leagues = new ArrayList<>(List.of("all"));
    /** "all" mode: only import leagues whose current season has odds coverage (/leagues?current=true). */
    private boolean onlyLeaguesWithOdds = true;
    /** Display order on the matches screen; leagues not listed follow, by kickoff. */
    private List<String> priorityLeagues = new ArrayList<>(
            List.of("203", "204", "206", "2", "3", "848", "39", "140", "135", "78", "61", "88", "94", "144"));
    /** Season start year. Null = derived from the date (July or later => this year, else last year). */
    private Integer season;
    /** Bookmaker id used for odds (8 = Bet365). */
    private Long bookmakerId = 8L;
    /** Spacing between requests (free plan: 10 req/min). */
    private long minRequestIntervalMs = 6_500;
    /** Low-priority calls (odds) are skipped when the remaining daily quota drops to this value. */
    private int dailyRequestReserve = 10;
    /** Our own daily ceiling (well below the plan's limit). 0 = no ceiling. */
    private int dailyBudget = 0;
    /** Odds refreshes stop once this many requests were used today (0 = only the budget applies). */
    private int oddsStopAt = 0;
    /** Live score polling stops once this many requests were used today (0 = only the budget applies). */
    private int liveStopAt = 0;

    /** When a league+date odds call misses a fixture, ask for that fixture directly (costs 1 request each). */
    private boolean fixtureFallback = true;

    public boolean isAllLeagues() {
        return leagueIds().isEmpty()
                || leagues.stream().map(String::trim).anyMatch(l -> l.equalsIgnoreCase("all") || l.equals("*"));
    }

    /** Explicit league ids (empty in "all" mode). */
    public List<Long> leagueIds() {
        return leagues.stream()
                .map(String::trim)
                .filter(l -> l.matches("\\d+"))
                .map(Long::valueOf)
                .toList();
    }

    /** Leagues in display order: the priority list, or the explicit league list when no priority is set. */
    public List<String> displayOrder() {
        List<String> order = priorityLeagues.stream().map(String::trim).filter(l -> !l.isEmpty()).toList();
        return !order.isEmpty() ? order : leagueIds().stream().map(String::valueOf).toList();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public int resolveSeason(LocalDate today) {
        if (season != null) {
            return season;
        }
        return today.getMonthValue() >= 7 ? today.getYear() : today.getYear() - 1;
    }
}
