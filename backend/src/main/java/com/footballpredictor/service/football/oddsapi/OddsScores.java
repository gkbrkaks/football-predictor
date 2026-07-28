package com.footballpredictor.service.football.oddsapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OddsScores {
    private Integer home;
    private Integer away;
    private Map<String, OddsPeriodScore> periods;
}
