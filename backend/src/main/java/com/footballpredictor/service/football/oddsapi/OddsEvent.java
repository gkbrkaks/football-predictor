package com.footballpredictor.service.football.oddsapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OddsEvent {
    private Long id;
    private String home;
    private String away;
    private String date;
    private String status;
    private OddsScores scores;
    /** {"name": "England - Premier League", "slug": "england-premier-league"} (or a plain string). */
    private com.fasterxml.jackson.databind.JsonNode league;
}
