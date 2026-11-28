package com.footballpredictor.service.football.apifootball;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Envelope;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.FixtureItem;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.OddsItem;
import com.footballpredictor.service.football.apifootball.ApiFootballRateLimiter.Priority;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Thin HTTP client for API-Football v3. The key travels in a header, never in the URL/logs. */
@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "api-football")
@Slf4j
public class ApiFootballClient {

    static final String KEY_HEADER = "x-apisports-key";
    static final String REMAINING_HEADER = "x-ratelimit-requests-remaining";
    private static final int MAX_PAGES = 10;

    private final RestClient restClient;
    private final ApiFootballProperties properties;
    private final ApiFootballRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    @Autowired
    public ApiFootballClient(ApiFootballProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, RestClient.builder());
    }

    ApiFootballClient(ApiFootballProperties properties, ObjectMapper objectMapper, RestClient.Builder builder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.rateLimiter = new ApiFootballRateLimiter(
                properties.getMinRequestIntervalMs(), properties.getDailyRequestReserve());
        this.restClient = builder
                .baseUrl(properties.getBaseUrl())
                .defaultHeader(KEY_HEADER, properties.getApiKey() == null ? "" : properties.getApiKey())
                .build();
        if (properties.isConfigured()) {
            log.info("API-Football client ready (leagues={}, bookmaker={})",
                    properties.isAllLeagues() ? "all" : properties.leagueIds(), properties.getBookmakerId());
        } else {
            log.warn("API-Football key missing — set API_FOOTBALL_KEY in backend/.env");
        }
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public int remainingToday() {
        return rateLimiter.remainingToday();
    }

    public List<ApiFootballDtos.LeagueItem> leagues(Map<String, Object> params) {
        return get("/leagues", params, ApiFootballDtos.LeagueItem.class, Priority.HIGH).items();
    }

    public List<FixtureItem> fixtures(Map<String, Object> params) {
        return get("/fixtures", params, FixtureItem.class, Priority.HIGH).items();
    }

    /** All pages of /odds for the given filter. */
    public List<OddsItem> odds(Map<String, Object> params) {
        List<OddsItem> all = new ArrayList<>();
        int page = 1;
        int total;
        do {
            Map<String, Object> pageParams = new LinkedHashMap<>(params);
            if (page > 1) {
                pageParams.put("page", page);
            }
            Envelope<OddsItem> envelope = get("/odds", pageParams, OddsItem.class, Priority.LOW);
            all.addAll(envelope.items());
            total = Math.min(envelope.totalPages(), MAX_PAGES);
            page++;
        } while (page <= total);
        return all;
    }

    <T> Envelope<T> get(String path, Map<String, Object> params, Class<T> itemType, Priority priority) {
        if (!isConfigured() || !rateLimiter.acquire(priority)) {
            return Envelope.empty();
        }
        try {
            ResponseEntity<String> response = restClient.get()
                    .uri(uri -> {
                        var b = uri.path(path);
                        params.forEach(b::queryParam);
                        return b.build();
                    })
                    .retrieve()
                    .toEntity(String.class);
            rateLimiter.updateRemaining(response.getHeaders().getFirst(REMAINING_HEADER));

            if (response.getBody() == null || response.getBody().isBlank()) {
                return Envelope.empty();
            }
            JavaType type = objectMapper.getTypeFactory().constructParametricType(Envelope.class, itemType);
            Envelope<T> envelope = objectMapper.readValue(response.getBody(), type);
            if (envelope.hasErrors()) {
                // e.g. {"requests":"You have reached the request limit for the day"} or {"token": "..."}
                log.error("API-Football {} {} returned errors: {}", path, params, envelope.errors());
                if (envelope.errors().has("requests")) {
                    rateLimiter.updateRemaining("0");
                }
                return Envelope.empty();
            }
            return envelope;
        } catch (Exception e) {
            log.error("API-Football {} {} failed: {}", path, params, e.getMessage());
            return Envelope.empty();
        }
    }
}
