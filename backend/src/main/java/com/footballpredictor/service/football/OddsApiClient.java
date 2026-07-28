package com.footballpredictor.service.football;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.footballpredictor.config.OddsApiProperties;
import com.footballpredictor.service.football.oddsapi.OddsEvent;
import com.footballpredictor.service.football.oddsapi.OddsEventOdds;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@Slf4j
public class OddsApiClient {

    private static final int LOG_PREVIEW_SIZE = 10;

    private record CachedOdds(OddsEventOdds data, Instant expiresAt) {}

    private final ConcurrentHashMap<String, CachedOdds> oddsCache = new ConcurrentHashMap<>();

    private final RestClient restClient;
    private final OddsApiProperties properties;
    private final OddsApiRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public OddsApiClient(OddsApiProperties properties, OddsApiRateLimiter rateLimiter, ObjectMapper objectMapper) {
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .build();
        if (isConfigured()) {
            log.info("Odds-API.io client ready (api key configured)");
        } else {
            log.warn("Odds-API.io api key missing — set ODDS_API_KEY in backend/.env");
        }
    }

    public List<OddsEvent> fetchEvents() {
        return fetchEvents(null);
    }

    public List<OddsEvent> fetchSettledEvents() {
        return fetchEvents("settled");
    }

    public Optional<OddsEventOdds> fetchOdds(String eventId) {
        return fetchOdds(eventId, false);
    }

    public List<OddsEventOdds> fetchOddsMulti(List<String> eventIds) {
        if (!isConfigured() || eventIds == null || eventIds.isEmpty()) {
            return List.of();
        }

        List<String> ids = eventIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .limit(10)
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }

        rateLimiter.acquire(OddsApiRateLimiter.Channel.ODDS);

        try {
            String eventIdsParam = String.join(",", ids);
            String raw = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/odds/multi")
                            .queryParam("apiKey", properties.getApiKey())
                            .queryParam("eventIds", eventIdsParam)
                            .queryParam("bookmakers", properties.getBookmakers())
                            .build())
                    .retrieve()
                    .body(String.class);

            if (raw == null || raw.isBlank()) {
                return List.of();
            }

            List<OddsEventOdds> results = objectMapper.readValue(
                    raw, new TypeReference<List<OddsEventOdds>>() {});

            Instant expiresAt = Instant.now().plusSeconds(properties.getOddsCacheTtlSeconds());
            for (OddsEventOdds odds : results) {
                if (odds != null && odds.getId() != null) {
                    oddsCache.put(String.valueOf(odds.getId()), new CachedOdds(odds, expiresAt));
                }
            }
            log.info("Fetched odds for {} events via /odds/multi", results.size());
            return results;
        } catch (Exception e) {
            log.error("Failed to fetch multi odds from Odds-API.io: {}", e.getMessage());
            return List.of();
        }
    }

    public Optional<OddsEventOdds> fetchOdds(String eventId, boolean nonBlocking) {
        if (!isConfigured()) {
            return Optional.empty();
        }

        CachedOdds cached = oddsCache.get(eventId);
        if (cached != null && cached.expiresAt.isAfter(Instant.now())) {
            log.debug("Odds cache hit for event {}", eventId);
            return Optional.of(cached.data);
        }

        if (nonBlocking) {
            if (!rateLimiter.tryAcquire(OddsApiRateLimiter.Channel.ODDS, 5_000)) {
                log.debug("Odds API busy, skipping fetch for event {}", eventId);
                return cached != null ? Optional.of(cached.data) : Optional.empty();
            }
        } else {
            rateLimiter.acquire(OddsApiRateLimiter.Channel.ODDS);
        }

        try {
            OddsEventOdds odds = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/odds")
                            .queryParam("apiKey", properties.getApiKey())
                            .queryParam("eventId", eventId)
                            .queryParam("bookmakers", properties.getBookmakers())
                            .build())
                    .retrieve()
                    .body(OddsEventOdds.class);
            if (odds != null) {
                oddsCache.put(eventId, new CachedOdds(
                        odds,
                        Instant.now().plusSeconds(properties.getOddsCacheTtlSeconds())
                ));
            }
            return Optional.ofNullable(odds);
        } catch (Exception e) {
            log.error("Failed to fetch odds for event {} from Odds-API.io: {}", eventId, e.getMessage());
            return cached != null ? Optional.of(cached.data) : Optional.empty();
        }
    }

    public Optional<OddsEvent> fetchEventById(String externalId) {
        if (!isConfigured()) {
            return Optional.empty();
        }

        rateLimiter.acquire(OddsApiRateLimiter.Channel.RESULTS);

        try {
            OddsEvent event = restClient.get()
                    .uri("/events/{id}?apiKey={apiKey}", externalId, properties.getApiKey())
                    .retrieve()
                    .body(OddsEvent.class);
            return Optional.ofNullable(event);
        } catch (Exception e) {
            log.warn("Failed to fetch event {} from Odds-API.io: {}", externalId, e.getMessage());
            return Optional.empty();
        }
    }

    private List<OddsEvent> fetchEvents(String statusFilter) {
        if (!isConfigured()) {
            log.warn("Odds-API.io api key is not configured (ODDS_API_KEY)");
            return List.of();
        }

        OddsApiRateLimiter.Channel channel = "settled".equalsIgnoreCase(statusFilter)
                ? OddsApiRateLimiter.Channel.RESULTS
                : OddsApiRateLimiter.Channel.EVENTS;

        List<OddsEvent> all = new ArrayList<>();
        int skip = 0;
        int pageSize = properties.getPageSize();

        while (true) {
            rateLimiter.acquire(channel);
            List<OddsEvent> page = fetchEventsPage(skip, pageSize, statusFilter);
            if (page.isEmpty()) {
                break;
            }
            all.addAll(page);
            if (page.size() < pageSize) {
                break;
            }
            skip += pageSize;
        }


        return all;
    }

    private List<OddsEvent> fetchEventsPage(int skip, int limit, String statusFilter) {
        try {
            String raw = restClient.get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder
                                .path("/events")
                                .queryParam("apiKey", properties.getApiKey())
                                .queryParam("sport", properties.getSport())
                                .queryParam("limit", limit)
                                .queryParam("skip", skip);
                        if (statusFilter != null && !statusFilter.isBlank()) {
                            builder.queryParam("status", statusFilter);
                        }
                        return builder.build();
                    })
                    .retrieve()
                    .body(String.class);

            if (raw == null || raw.isBlank()) {
                return List.of();
            }

            if (skip == 0) {
                logFirstEventsPreview(raw, statusFilter);
            }

            return objectMapper.readValue(raw, new TypeReference<List<OddsEvent>>() {});
        } catch (Exception e) {
            log.error("Failed to fetch events from Odds-API.io: {}", e.getMessage());
            return List.of();
        }
    }

    private void logFirstEventsPreview(String raw, String statusFilter) {
        try {
            JsonNode root = objectMapper.readTree(raw);
            if (!root.isArray()) {
                //log.info("Odds-API.io /events response (status={}):\n{}", statusFilter, raw);
                return;
            }

            ArrayNode preview = objectMapper.createArrayNode();
            int count = Math.min(LOG_PREVIEW_SIZE, root.size());
            for (int i = 0; i < count; i++) {
                preview.add(root.get(i));
            }

            String pretty = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(preview);
            //log.info("Odds-API.io /events — first {} of {} (status={}):\n{}",
                    //count, root.size(), statusFilter, pretty);
        } catch (Exception e) {
            log.warn("Could not format Odds-API.io preview: {}", e.getMessage());
        }
    }

    public boolean isConfigured() {
        return properties.getApiKey() != null && !properties.getApiKey().isBlank();
    }
}
