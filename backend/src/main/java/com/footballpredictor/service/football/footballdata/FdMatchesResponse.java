package com.footballpredictor.service.football.footballdata;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FdMatchesResponse {
    private List<FdMatch> matches = new ArrayList<>();
}
