package com.footballpredictor.service.football;

import com.footballpredictor.config.OddsApiProperties;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class OddsApiRateLimiterTest {

    private OddsApiRateLimiter limiter() {
        OddsApiProperties p = new OddsApiProperties();
        p.setMinRequestIntervalMs(120_000);
        p.setOddsMinRequestIntervalMs(500);
        p.setEventsRateLimitPerMinute(1);
        p.setOddsRateLimitPerMinute(100);
        return new OddsApiRateLimiter(p);
    }

    @Test
    void slotsAreSpacedPerChannel() {
        OddsApiRateLimiter limiter = limiter();
        long first = limiter.reserve(OddsApiRateLimiter.Channel.EVENTS, Long.MAX_VALUE);
        long second = limiter.reserve(OddsApiRateLimiter.Channel.EVENTS, Long.MAX_VALUE);
        assertThat(second - first).isGreaterThanOrEqualTo(60_000);
    }

    @Test
    void tryAcquireDoesNotReserveWhenWaitIsTooLong() {
        OddsApiRateLimiter limiter = limiter();
        limiter.reserve(OddsApiRateLimiter.Channel.EVENTS, Long.MAX_VALUE);
        assertThat(limiter.tryAcquire(OddsApiRateLimiter.Channel.EVENTS, 1_000)).isFalse();
    }

    @Test
    void longWaitOnOneChannelDoesNotBlockAnother() throws Exception {
        OddsApiRateLimiter limiter = limiter();
        limiter.acquire(OddsApiRateLimiter.Channel.EVENTS);
        // this thread now sleeps ~2 minutes for the next events slot
        CompletableFuture<Void> blocked = CompletableFuture.runAsync(
                () -> limiter.acquire(OddsApiRateLimiter.Channel.EVENTS));

        Thread.sleep(100);
        CompletableFuture<Boolean> odds = CompletableFuture.supplyAsync(
                () -> limiter.tryAcquire(OddsApiRateLimiter.Channel.ODDS, 5_000));
        assertThat(odds.get(2, TimeUnit.SECONDS)).isTrue();
        blocked.cancel(true);
    }
}
