package com.ninetyduel.service.football;

import com.ninetyduel.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ExternalMatchResultDto {
    private String externalId;
    private int homeScore;
    private int awayScore;
    private PredictionPick result;
    private Integer htHomeScore;
    private Integer htAwayScore;
}
