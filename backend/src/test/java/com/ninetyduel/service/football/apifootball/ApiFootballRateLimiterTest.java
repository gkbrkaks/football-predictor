package com.ninetyduel.service.football.apifootball;

import com.ninetyduel.service.football.apifootball.ApiFootballRateLimiter.Priority;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiFootballRateLimiterTest {

    @Test
    void oddsStopFirstThenLiveAndResultsRunUntilTheBudget() {
        var limiter = new ApiFootballRateLimiter(0, 0, 100, 80, 90);
        limiter.updateLimit("70000");
        limiter.updateRemaining(String.valueOf(70000 - 85)); // 85 used today

        assertThat(limiter.acquire(Priority.LOW, "odds")).isFalse();
        assertThat(limiter.acquire(Priority.LIVE, "live")).isTrue();
        assertThat(limiter.acquire(Priority.HIGH, "results")).isTrue();

        limiter.updateRemaining(String.valueOf(70000 - 95));
        assertThat(limiter.acquire(Priority.LIVE, "live")).isFalse();
        assertThat(limiter.acquire(Priority.HIGH, "results")).isTrue();

        limiter.updateRemaining(String.valueOf(70000 - 100));
        assertThat(limiter.acquire(Priority.HIGH, "results")).isFalse();
    }

    @Test
    void countsRequestsPerJobAndNeverReportsLessThanItSent() {
        var limiter = new ApiFootballRateLimiter(0, 0, 50000, 45000, 48000);
        limiter.acquire(Priority.LIVE, "live");
        limiter.acquire(Priority.LIVE, "live");
        limiter.acquire(Priority.LOW, "odds");

        assertThat(limiter.sentByJob()).containsEntry("live", 2).containsEntry("odds", 1);
        assertThat(limiter.usedToday()).isEqualTo(3); // API count unknown yet
    }
}
