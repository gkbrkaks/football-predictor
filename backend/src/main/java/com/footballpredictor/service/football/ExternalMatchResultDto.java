package com.footballpredictor.service.football;

import com.footballpredictor.enums.PredictionPick;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ExternalMatchResultDto {
    private String externalId;
    private int homeScore;
    private int awayScore;
    private PredictionPick result;
}
