package com.footballpredictor.service.football.oddsapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OddsMarket {
    private String name;
    private List<Map<String, Object>> odds = new ArrayList<>();
    private String updatedAt;
}
