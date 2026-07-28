package com.footballpredictor.service.football.footballdata;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FdScoreDetail {
    private Integer home;
    private Integer away;
}
