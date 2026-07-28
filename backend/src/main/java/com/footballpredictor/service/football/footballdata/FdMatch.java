package com.footballpredictor.service.football.footballdata;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FdMatch {
    private Long id;
    private String utcDate;
    private String status;
    private FdTeam homeTeam;
    private FdTeam awayTeam;
    private FdScore score;
}
