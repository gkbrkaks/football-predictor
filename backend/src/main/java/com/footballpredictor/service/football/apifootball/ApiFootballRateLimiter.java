package com.footballpredictor.service.football.apifootball;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Spaces requests and tracks the remaining daily quota reported by the API.
 * Slots are reserved under a short lock and the wait happens outside it, so callers never
 * hold a monitor while sleeping.
 */
@Slf4j
public class ApiFootballRateLimiter {

    public enum Priority { HIGH, LOW }

    private final long minIntervalMs;
    private final int dailyReserve;
    private final Object lock = new Object();
    private long nextSlotAt = 0L;
    /** -1 = unknown (no response seen yet). */
    private final AtomicInteger remainingToday = new AtomicInteger(-1);
    /** Daily quota resets at 00:00 UTC; a value from a previous day is no longer meaningful. */
    private volatile LocalDate remainingDate = null;

    public ApiFootballRateLimiter(long minIntervalMs, int dailyReserve) {
        this.minIntervalMs = Math.max(0, minIntervalMs);
        this.dailyReserve = Math.max(0, dailyReserve);
    }

    /** @return false if the call should be skipped to protect the daily quota. */
    public boolean acquire(Priority priority) {
        int remaining = remainingToday();
        if (remaining == 0 || (priority == Priority.LOW && remaining >= 0 && remaining <= dailyReserve)) {
            log.warn("API-Football daily quota low ({} left) — skipping {} priority call", remaining, priority);
            return false;
        }
        long waitMs;
        synchronized (lock) {
            long now = System.currentTimeMillis();
            long slot = Math.max(now, nextSlotAt);
            nextSlotAt = slot + minIntervalMs;
            waitMs = slot - now;
        }
        if (waitMs > 0) {
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    public void updateRemaining(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return;
        }
        try {
            remainingToday.set(Integer.parseInt(headerValue.trim()));
            remainingDate = LocalDate.now(ZoneOffset.UTC);
        } catch (NumberFormatException ignored) {
            // header missing/garbled: keep last known value
        }
    }

    public int remainingToday() {
        if (remainingDate == null || !remainingDate.equals(LocalDate.now(ZoneOffset.UTC))) {
            return -1;
        }
        return remainingToday.get();
    }
}
