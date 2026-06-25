package com.footballpredictor.service.football;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ExternalMatchDto {
    private String externalId;
    private String homeTeam;
    private String awayTeam;
    private Instant kickoffAt;
}
