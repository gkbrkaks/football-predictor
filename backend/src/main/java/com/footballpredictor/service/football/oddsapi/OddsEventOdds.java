package com.footballpredictor.service.football.oddsapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OddsEventOdds {
    private Long id;
    private String home;
    private String away;
    private String date;
    private String status;
    private Map<String, List<OddsMarket>> bookmakers = new LinkedHashMap<>();
}
