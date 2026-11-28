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
    private FdCompetition competition;
    private FdArea area;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FdCompetition {
        private Long id;
        private String name;
        private String emblem;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FdArea {
        private String name;
        private String flag;
    }
}
