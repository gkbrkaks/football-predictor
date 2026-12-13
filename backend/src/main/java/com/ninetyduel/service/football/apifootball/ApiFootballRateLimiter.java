package com.ninetyduel.service.football.apifootball;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Spaces requests, tracks the daily quota and keeps our own daily budget.
 * <ul>
 *   <li>LOW (odds) stops at {@code oddsStopAt} used requests or near the plan's reserve,</li>
 *   <li>LIVE (live scores) stops at {@code liveStopAt},</li>
 *   <li>HIGH (results, fixtures) runs until {@code dailyBudget}.</li>
 * </ul>
 * "Used today" is the larger of what the API reports (limit - remaining) and what this process sent,
 * so a restart does not reset the budget. Slots are reserved under a short lock and the wait happens
 * outside it, so callers never hold a monitor while sleeping.
 */
@Slf4j
public class ApiFootballRateLimiter {

    public enum Priority { HIGH, LIVE, LOW }

    private final long minIntervalMs;
    private final int dailyReserve;
    private final int dailyBudget;
    private final int oddsStopAt;
    private final int liveStopAt;
    private final Object lock = new Object();
    private long nextSlotAt = 0L;
    /** -1 = unknown (no response seen yet). */
    private final AtomicInteger remainingToday = new AtomicInteger(-1);
    private final AtomicInteger limitToday = new AtomicInteger(-1);
    /** Daily quota resets at 00:00 UTC; a value from a previous day is no longer meaningful. */
    private volatile LocalDate remainingDate = null;

    private volatile LocalDate countDate = LocalDate.now(ZoneOffset.UTC);
    private final Map<String, AtomicInteger> sentByJob = new ConcurrentHashMap<>();

    public ApiFootballRateLimiter(long minIntervalMs, int dailyReserve) {
        this(minIntervalMs, dailyReserve, 0, 0, 0);
    }

    public ApiFootballRateLimiter(long minIntervalMs, int dailyReserve, int dailyBudget, int oddsStopAt, int liveStopAt) {
        this.minIntervalMs = Math.max(0, minIntervalMs);
        this.dailyReserve = Math.max(0, dailyReserve);
        this.dailyBudget = Math.max(0, dailyBudget);
        this.oddsStopAt = Math.max(0, oddsStopAt);
        this.liveStopAt = Math.max(0, liveStopAt);
    }

    public boolean acquire(Priority priority) {
        return acquire(priority, null);
    }

    /** @return false if the call should be skipped to protect the daily quota / budget. */
    public boolean acquire(Priority priority, String job) {
        int remaining = remainingToday();
        if (remaining == 0 || (priority == Priority.LOW && remaining >= 0 && remaining <= dailyReserve)) {
            log.warn("API-Football daily quota low ({} left) — skipping {} priority call", remaining, priority);
            return false;
        }
        int stopAt = stopAt(priority);
        int used = usedToday();
        if (stopAt > 0 && used >= stopAt) {
            log.warn("API-Football daily budget: {} used, {} calls stop at {} — skipping", used, priority, stopAt);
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
        rollCountsIfNewDay();
        sentByJob.computeIfAbsent(job == null ? "other" : job, k -> new AtomicInteger()).incrementAndGet();
        return true;
    }

    private int stopAt(Priority priority) {
        int specific = switch (priority) {
            case LOW -> oddsStopAt;
            case LIVE -> liveStopAt;
            case HIGH -> 0;
        };
        if (specific > 0 && dailyBudget > 0) {
            return Math.min(specific, dailyBudget);
        }
        return specific > 0 ? specific : dailyBudget;
    }

    public void updateRemaining(String headerValue) {
        Integer value = parse(headerValue);
        if (value != null) {
            remainingToday.set(value);
            remainingDate = LocalDate.now(ZoneOffset.UTC);
        }
    }

    public void updateLimit(String headerValue) {
        Integer value = parse(headerValue);
        if (value != null) {
            limitToday.set(value);
        }
    }

    public int remainingToday() {
        if (remainingDate == null || !remainingDate.equals(LocalDate.now(ZoneOffset.UTC))) {
            return -1;
        }
        return remainingToday.get();
    }

    /** Requests used today: the API's own count when known, never less than what this process sent. */
    public int usedToday() {
        int sent = sentToday();
        int remaining = remainingToday();
        int limit = limitToday.get();
        if (remaining >= 0 && limit > 0) {
            return Math.max(sent, limit - remaining);
        }
        return sent;
    }

    public int sentToday() {
        rollCountsIfNewDay();
        return sentByJob.values().stream().mapToInt(AtomicInteger::get).sum();
    }

    /** Requests this process sent today, per job (in-memory: a restart starts from zero). */
    public Map<String, Integer> sentByJob() {
        rollCountsIfNewDay();
        Map<String, Integer> out = new LinkedHashMap<>();
        sentByJob.forEach((k, v) -> out.put(k, v.get()));
        return out;
    }

    public int dailyBudget() {
        return dailyBudget;
    }

    public int oddsStopAt() {
        return stopAt(Priority.LOW);
    }

    public int liveStopAt() {
        return stopAt(Priority.LIVE);
    }

    private void rollCountsIfNewDay() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        if (!today.equals(countDate)) {
            synchronized (sentByJob) {
                if (!today.equals(countDate)) {
                    sentByJob.clear();
                    countDate = today;
                }
            }
        }
    }

    private static Integer parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(headerValue.trim());
        } catch (NumberFormatException ignored) {
            return null; // header missing/garbled: keep last known value
        }
    }
}
