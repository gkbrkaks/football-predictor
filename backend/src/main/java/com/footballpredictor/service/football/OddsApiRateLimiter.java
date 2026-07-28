package com.footballpredictor.service.football;

import com.footballpredictor.config.OddsApiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
public class OddsApiRateLimiter {

    public enum Channel {
        EVENTS,
        RESULTS,
        ODDS
    }

    private final Map<Channel, Integer> limits;
    private final Map<Channel, Long> minIntervalMs;
    private final Map<Channel, Deque<Long>> timestamps = new EnumMap<>(Channel.class);
    private final Map<Channel, Long> lastRequestAt = new EnumMap<>(Channel.class);
    private final long globalMinIntervalMs;
    private long lastGlobalRequestAt = 0L;

    public OddsApiRateLimiter(OddsApiProperties properties) {
        globalMinIntervalMs = Math.max(1000, properties.getMinRequestIntervalMs());
        limits = Map.of(
                Channel.EVENTS, Math.max(1, properties.getEventsRateLimitPerMinute()),
                Channel.RESULTS, Math.max(1, properties.getResultsRateLimitPerMinute()),
                Channel.ODDS, Math.max(1, properties.getOddsRateLimitPerMinute())
        );
        minIntervalMs = Map.of(
                Channel.EVENTS, (long) Math.max(1000, properties.getMinRequestIntervalMs()),
                Channel.RESULTS, (long) Math.max(1000, properties.getMinRequestIntervalMs()),
                Channel.ODDS, (long) Math.max(500, properties.getOddsMinRequestIntervalMs())
        );
        for (Channel channel : Channel.values()) {
            timestamps.put(channel, new ArrayDeque<>());
            lastRequestAt.put(channel, 0L);
        }
    }

    public synchronized void acquire(Channel channel) {
        long waitMs = requiredWaitMs(channel);
        if (waitMs > 0) {
            sleep(waitMs);
        }
        recordAcquire(channel);
    }

    public synchronized boolean tryAcquire(Channel channel, long maxWaitMs) {
        long waitMs = requiredWaitMs(channel);
        if (waitMs > maxWaitMs) {
            return false;
        }
        if (waitMs > 0) {
            sleep(waitMs);
        }
        recordAcquire(channel);
        return true;
    }

    private long requiredWaitMs(Channel channel) {
        long now = System.currentTimeMillis();
        long waitMs = 0L;

        if (channel != Channel.ODDS
                && lastGlobalRequestAt > 0
                && now - lastGlobalRequestAt < globalMinIntervalMs) {
            waitMs = Math.max(waitMs, globalMinIntervalMs - (now - lastGlobalRequestAt));
        }

        now += waitMs;
        Deque<Long> window = timestamps.get(channel);
        int limit = limits.get(channel);
        long channelMinInterval = minIntervalMs.get(channel);

        while (!window.isEmpty() && now - window.peekFirst() >= 60_000L) {
            window.pollFirst();
        }

        if (window.size() >= limit) {
            waitMs = Math.max(waitMs, 60_000L - (now - window.peekFirst()) + 50L);
            now += 60_000L - (now - window.peekFirst()) + 50L;
        }

        long sinceLast = now - lastRequestAt.get(channel);
        if (lastRequestAt.get(channel) > 0 && sinceLast < channelMinInterval) {
            waitMs = Math.max(waitMs, channelMinInterval - sinceLast);
        }

        return waitMs;
    }

    private void recordAcquire(Channel channel) {
        long now = System.currentTimeMillis();
        Deque<Long> window = timestamps.get(channel);

        while (!window.isEmpty() && now - window.peekFirst() >= 60_000L) {
            window.pollFirst();
        }

        window.addLast(now);
        lastRequestAt.put(channel, now);
        lastGlobalRequestAt = now;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(Math.max(1, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
