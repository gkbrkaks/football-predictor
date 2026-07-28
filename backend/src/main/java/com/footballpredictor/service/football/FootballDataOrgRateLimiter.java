package com.footballpredictor.service.football;

import com.footballpredictor.config.FootballDataOrgProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "football-data")
public class FootballDataOrgRateLimiter {

    private final int maxRequestsPerMinute;
    private final long minIntervalMs;
    private final Deque<Long> requestTimestamps = new ArrayDeque<>();
    private long lastRequestAt = 0L;

    public FootballDataOrgRateLimiter(FootballDataOrgProperties properties) {
        this.maxRequestsPerMinute = Math.max(1, properties.getRateLimitPerMinute());
        this.minIntervalMs = Math.max(1000, properties.getMinRequestIntervalMs());
    }

    public synchronized void acquire() {
        long now = System.currentTimeMillis();

        while (!requestTimestamps.isEmpty() && now - requestTimestamps.peekFirst() >= 60_000L) {
            requestTimestamps.pollFirst();
        }

        if (requestTimestamps.size() >= maxRequestsPerMinute) {
            long waitMs = 60_000L - (now - requestTimestamps.peekFirst()) + 50L;
            sleep(waitMs);
            acquire();
            return;
        }

        long sinceLast = now - lastRequestAt;
        if (lastRequestAt > 0 && sinceLast < minIntervalMs) {
            sleep(minIntervalMs - sinceLast);
            now = System.currentTimeMillis();
        }

        requestTimestamps.addLast(now);
        lastRequestAt = now;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(Math.max(1, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
