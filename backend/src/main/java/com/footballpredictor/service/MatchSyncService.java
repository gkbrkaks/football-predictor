package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.ExternalMatchDto;
import com.footballpredictor.service.football.ExternalMatchResultDto;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MatchSyncService {

    private final FootballDataProvider footballDataProvider;
    private final MatchRepository matchRepository;
    private final ScoringService scoringService;

    @Transactional
    public List<Match> syncUpcomingMatches() {
        LocalDate today = LocalDate.now();
        List<ExternalMatchDto> external = footballDataProvider.fetchUpcomingMatches(today, today.plusDays(14));

        return external.stream().map(dto -> {
            Match match = matchRepository.findByExternalId(dto.getExternalId())
                    .orElse(Match.builder()
                            .externalId(dto.getExternalId())
                            .status(MatchStatus.SCHEDULED)
                            .build());
            match.setHomeTeam(dto.getHomeTeam());
            match.setAwayTeam(dto.getAwayTeam());
            match.setKickoffAt(dto.getKickoffAt());
            return matchRepository.save(match);
        }).toList();
    }

    @Transactional
    public void syncMatchResult(String externalId) {
        footballDataProvider.fetchMatchResult(externalId).ifPresent(result -> {
            matchRepository.findByExternalId(externalId).ifPresent(match -> {
                match.setHomeScore(result.getHomeScore());
                match.setAwayScore(result.getAwayScore());
                match.setResult(result.getResult());
                match.setStatus(MatchStatus.FINISHED);
                matchRepository.save(match);
                scoringService.scoreFinishedMatch(match);
            });
        });
    }

    @Transactional
    public void scoreMatchIfNeeded(Match match) {
        scoringService.scoreFinishedMatch(match);
    }
}
