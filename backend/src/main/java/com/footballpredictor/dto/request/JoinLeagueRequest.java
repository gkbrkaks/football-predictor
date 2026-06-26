package com.footballpredictor.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class JoinLeagueRequest {
    @NotBlank
    private String inviteCode;
}
