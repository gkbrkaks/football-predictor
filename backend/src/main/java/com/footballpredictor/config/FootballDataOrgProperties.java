package com.footballpredictor.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "football.data.football-data")
public class FootballDataOrgProperties {

    private String baseUrl = "https://api.football-data.org";
    private String token = "";
    /** Comma-separated numeric competition IDs; empty = all free-tier competitions */
    private String competitions = "";
    private int daysAhead = 10;
    private int rateLimitPerMinute = 10;
    private int minRequestIntervalMs = 6500;
}
