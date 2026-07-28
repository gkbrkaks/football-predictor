package com.footballpredictor.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "football.data.odds-api")
public class OddsApiProperties {

    private String baseUrl = "https://api.odds-api.io/v3";
    private String apiKey = "";
    private String sport = "football";
    private int eventsRateLimitPerMinute = 1;
    private int resultsRateLimitPerMinute = 1;
    private int oddsRateLimitPerMinute = 1;
    private int minRequestIntervalMs = 120_000;
    private int oddsMinRequestIntervalMs = 5_000;
    private int oddsCacheTtlSeconds = 300;
    private int pageSize = 5000;
    private String bookmakers = "Bet365,Unibet";
}
