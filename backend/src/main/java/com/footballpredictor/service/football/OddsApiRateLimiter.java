package com.footballpredictor.service.football;

import com.footballpredictor.config.OddsApiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

/**
 * Per-channel sliding-window limiter for Odds-API.io.
 * The next free slot is reserved under a short lock and the caller sleeps <b>outside</b> it,
 * so one waiting thread (e.g. a 2-minute events wait) never blocks callers of other channels.
 */
@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
public class OddsApiRateLimiter {

    public enum Channel {
        EVENTS,
        RESULTS,
        ODDS
    }

    private static final long WINDOW_MS = 60_000L;

    private final Map<Channel, Integer> limits;
    private final Map<Channel, Long> minIntervalMs;
    private final long globalMinIntervalMs;

    private final Object lock = new Object();
    /** Reserved request times per channel (may lie in the future). */
    private final Map<Channel, Deque<Long>> reserved = new EnumMap<>(Channel.class);
    private long lastGlobalSlot = 0L;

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
            reserved.put(channel, new ArrayDeque<>());
        }
    }

    public void acquire(Channel channel) {
        sleepUntil(reserve(channel, Long.MAX_VALUE));
    }

    /** @return false (and reserves nothing) if the wait would exceed {@code maxWaitMs}. */
    public boolean tryAcquire(Channel channel, long maxWaitMs) {
        long slot = reserve(channel, maxWaitMs);
        if (slot < 0) {
            return false;
        }
        sleepUntil(slot);
        return true;
    }

    /** @return the reserved slot time, or -1 if it is further away than {@code maxWaitMs}. */
    long reserve(Channel channel, long maxWaitMs) {
        synchronized (lock) {
            long now = System.currentTimeMillis();
            Deque<Long> window = reserved.get(channel);
            while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_MS) {
                window.pollFirst();
            }

            long slot = now;
            if (!window.isEmpty()) {
                slot = Math.max(slot, window.peekLast() + minIntervalMs.get(channel));
            }
            if (window.size() >= limits.get(channel)) {
                // the oldest request in the window must expire first
                Long[] times = window.toArray(new Long[0]);
                long expiring = times[window.size() - limits.get(channel)];
                slot = Math.max(slot, expiring + WINDOW_MS + 50L);
            }
            if (channel != Channel.ODDS && lastGlobalSlot > 0) {
                slot = Math.max(slot, lastGlobalSlot + globalMinIntervalMs);
            }

            if (slot - now > maxWaitMs) {
                return -1;
            }
            window.addLast(slot);
            if (channel != Channel.ODDS) {
                lastGlobalSlot = slot;
            }
            return slot;
        }
    }

    private void sleepUntil(long slot) {
        long waitMs = slot - System.currentTimeMillis();
        if (waitMs <= 0) {
            return;
        }
        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
