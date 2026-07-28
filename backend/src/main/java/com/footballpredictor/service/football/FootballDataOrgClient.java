package com.footballpredictor.service.football;

import com.footballpredictor.config.FootballDataOrgProperties;
import com.footballpredictor.service.football.footballdata.FdMatch;
import com.footballpredictor.service.football.footballdata.FdMatchesResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "football-data")
@Slf4j
public class FootballDataOrgClient {

    private final RestClient restClient;
    private final FootballDataOrgProperties properties;
    private final FootballDataOrgRateLimiter rateLimiter;

    public FootballDataOrgClient(FootballDataOrgProperties properties, FootballDataOrgRateLimiter rateLimiter) {
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("X-Auth-Token", properties.getToken())
                .build();
        if (isConfigured()) {
            log.info("football-data.org client ready (token configured)");
        } else {
            log.warn("football-data.org token missing — set FOOTBALL_DATA_TOKEN in backend/.env");
        }
    }

    private static final int PAGE_SIZE = 100;

    /** GET /v4/matches — no date, competition or status filters. */
    public List<FdMatch> fetchAllMatches() {
        if (!isConfigured()) {
            log.warn("football-data.org token is not configured (FOOTBALL_DATA_TOKEN)");
            return List.of();
        }

        List<FdMatch> all = new java.util.ArrayList<>();
        int offset = 0;
        while (true) {
            List<FdMatch> page = fetchAllMatchesPage(offset);
            if (page.isEmpty()) {
                break;
            }
            all.addAll(page);
            if (page.size() < PAGE_SIZE) {
                break;
            }
            offset += PAGE_SIZE;
        }
        log.info("football-data.org /v4/matches returned {} matches total", all.size());
        return all;
    }

    private List<FdMatch> fetchAllMatchesPage(int offset) {
        rateLimiter.acquire();

        try {
            FdMatchesResponse response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v4/matches")
                            .queryParam("limit", PAGE_SIZE)
                            .queryParam("offset", offset)
                            .build())
                    .retrieve()
                    .body(FdMatchesResponse.class);

            if (response == null || response.getMatches() == null) {
                return List.of();
            }
            log.debug("football-data.org /v4/matches page offset={} size={}", offset, response.getMatches().size());
            return response.getMatches();
        } catch (Exception e) {
            log.error("Failed to fetch matches from football-data.org/v4/matches: {}", e.getMessage());
            return List.of();
        }
    }

    public Optional<FdMatch> fetchMatchById(String externalId) {
        if (!isConfigured()) {
            return Optional.empty();
        }

        rateLimiter.acquire();

        try {
            FdMatch match = restClient.get()
                    .uri("/v4/matches/{id}", externalId)
                    .retrieve()
                    .body(FdMatch.class);
            return Optional.ofNullable(match);
        } catch (Exception e) {
            log.warn("Failed to fetch match {} from football-data.org: {}", externalId, e.getMessage());
            return Optional.empty();
        }
    }

    public boolean isConfigured() {
        return properties.getToken() != null && !properties.getToken().isBlank();
    }
}
