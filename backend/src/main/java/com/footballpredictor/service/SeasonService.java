package com.footballpredictor.service;

import com.footballpredictor.dto.response.SeasonResponse;
import com.footballpredictor.entity.Season;
import com.footballpredictor.repository.SeasonRepository;
import com.footballpredictor.repository.SeasonRewardRepository;
import com.footballpredictor.dto.response.SeasonRewardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeasonService {

    private final SeasonRepository seasonRepository;
    private final SeasonRewardRepository seasonRewardRepository;

    @Transactional(readOnly = true)
    public SeasonResponse getActiveSeason() {
        Season season = seasonRepository.findFirstByActiveTrueOrderByStartDateDesc()
                .orElseThrow();
        return toResponse(season);
    }

    @Transactional(readOnly = true)
    public List<SeasonResponse> getAllSeasons() {
        return seasonRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<SeasonRewardResponse> getSeasonRewards(Long seasonId) {
        Season season = seasonRepository.findById(seasonId).orElseThrow();
        return seasonRewardRepository.findBySeasonOrderByRankFromAsc(season).stream()
                .map(r -> SeasonRewardResponse.builder()
                        .id(r.getId())
                        .rankFrom(r.getRankFrom())
                        .rankTo(r.getRankTo())
                        .rewardType(r.getRewardType().name())
                        .title(r.getTitle())
                        .description(r.getDescription())
                        .xpAmount(r.getXpAmount())
                        .badgeCode(r.getBadge() != null ? r.getBadge().getCode() : null)
                        .build())
                .toList();
    }

    private SeasonResponse toResponse(Season season) {
        return SeasonResponse.builder()
                .id(season.getId())
                .name(season.getName())
                .startDate(season.getStartDate())
                .endDate(season.getEndDate())
                .active(season.isActive())
                .build();
    }
}
