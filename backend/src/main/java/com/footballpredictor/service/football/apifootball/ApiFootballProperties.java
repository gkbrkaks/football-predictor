package com.footballpredictor.service.football.apifootball;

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
    /** League ids to follow, e.g. 203 = Süper Lig, 39 = Premier League. */
    private List<Long> leagues = new ArrayList<>(List.of(203L));
    /** Season start year. Null = derived from the date (July or later => this year, else last year). */
    private Integer season;
    /** Bookmaker id used for odds (8 = Bet365). */
    private Long bookmakerId = 8L;
    /** Spacing between requests (free plan: 10 req/min). */
    private long minRequestIntervalMs = 6_500;
    /** Low-priority calls (odds) are skipped when the remaining daily quota drops to this value. */
    private int dailyRequestReserve = 10;

    /** When a league+date odds call misses a fixture, ask for that fixture directly (costs 1 request each). */
    private boolean fixtureFallback = true;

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
