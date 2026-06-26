package com.footballpredictor.controller;

import com.footballpredictor.dto.response.SeasonResponse;
import com.footballpredictor.dto.response.SeasonRewardResponse;
import com.footballpredictor.service.SeasonService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/seasons")
@RequiredArgsConstructor
public class SeasonController {

    private final SeasonService seasonService;

    @GetMapping("/active")
    public SeasonResponse getActive() {
        return seasonService.getActiveSeason();
    }

    @GetMapping
    public List<SeasonResponse> getAll() {
        return seasonService.getAllSeasons();
    }

    @GetMapping("/{id}/rewards")
    public List<SeasonRewardResponse> getRewards(@PathVariable Long id) {
        return seasonService.getSeasonRewards(id);
    }
}
