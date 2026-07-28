package com.footballpredictor.service.football.oddsapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OddsPeriodScore {
    private Integer home;
    private Integer away;
}
