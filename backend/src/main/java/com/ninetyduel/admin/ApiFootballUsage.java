package com.ninetyduel.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ninetyduel.service.football.apifootball.ApiFootballProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Today's API-Football request count from its /status endpoint (that call does not count against the quota).
 * Cached for a few minutes so refreshing the admin page does not hit the provider every time.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiFootballUsage {

    private static final Duration CACHE = Duration.ofMinutes(3);

    private final ApiFootballProperties properties;
    private final ObjectMapper objectMapper;

    @Value("${football.data.provider:mock}")
    private String provider;

    private volatile Map<String, Object> cached;
    private volatile Instant cachedAt = Instant.EPOCH;

    public Map<String, Object> usage() {
        if (cached != null && cachedAt.plus(CACHE).isAfter(Instant.now())) {
            return cached;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("provider", provider);
        if (!"api-football".equals(provider) || !properties.isConfigured()) {
            out.put("configured", false);
            return out;
        }
        out.put("configured", true);
        try {
            String body = RestClient.create(properties.getBaseUrl()).get().uri("/status")
                    .header("x-apisports-key", properties.getApiKey())
                    .retrieve().body(String.class);
            JsonNode r = objectMapper.readTree(body == null ? "{}" : body).path("response");
            out.put("current", r.path("requests").path("current").asInt());
            out.put("limit", r.path("requests").path("limit_day").asInt());
            out.put("plan", r.path("subscription").path("plan").asText(null));
            out.put("end", r.path("subscription").path("end").asText(null));
        } catch (Exception e) {
            log.warn("API-Football status failed: {}", e.getMessage());
            out.put("error", "API-Football durumu alınamadı");
        }
        cached = out;
        cachedAt = Instant.now();
        return out;
    }
}
