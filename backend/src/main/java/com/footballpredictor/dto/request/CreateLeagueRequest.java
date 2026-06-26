package com.footballpredictor.dto.request;

import com.footballpredictor.enums.LeagueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateLeagueRequest {
    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull
    private LeagueType leagueType = LeagueType.PRIVATE;
}
