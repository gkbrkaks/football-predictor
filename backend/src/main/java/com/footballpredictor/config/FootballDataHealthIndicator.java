package com.footballpredictor.config;

import com.footballpredictor.service.football.FootballDataProvider;
import com.footballpredictor.service.football.apifootball.ApiFootballClient;
import com.footballpredictor.service.odds.OddsProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * /actuator/health component "footballData": active provider, whether it is configured and,
 * for API-Football, the remaining daily request quota. Always UP (a missing key must not make a
 * load balancer kill the API); check the details.
 */
@Component("footballData")
@RequiredArgsConstructor
public class FootballDataHealthIndicator implements HealthIndicator {

    private final FootballDataProvider provider;
    private final Optional<OddsProvider> oddsProvider;
    private final Optional<ApiFootballClient> apiFootballClient;

    @Value("${football.data.provider:api-football}")
    private String providerName;

    @Override
    public Health health() {
        boolean oddsConfigured = oddsProvider.map(OddsProvider::isConfigured).orElse(false);
        Health.Builder builder = Health.up();
        builder.withDetail("provider", providerName)
                .withDetail("providerClass", provider.getClass().getSimpleName())
                .withDetail("oddsConfigured", oddsConfigured);
        apiFootballClient.ifPresent(client -> {
            int remaining = client.remainingToday();
            builder.withDetail("remainingDailyRequests", remaining < 0 ? "unknown" : remaining);
        });
        return builder.build();
    }
}
