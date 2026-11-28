package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.ExternalMatchDto;
import com.footballpredictor.service.football.ExternalMatchResultDto;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchSyncService {

    private final FootballDataProvider footballDataProvider;
    private final MatchRepository matchRepository;
    private final ScoringService scoringService;

    @org.springframework.beans.factory.annotation.Value("${football.sync.days-ahead:7}")
    private int daysAhead = 7;

    @Transactional
    public List<Match> syncUpcomingMatches() {
        LocalDate today = LocalDate.now();
        List<ExternalMatchDto> external = footballDataProvider.fetchUpcomingMatches(today, today.plusDays(daysAhead));

        List<Match> saved = external.stream()
                .map(this::upsertMatch)
                .filter(java.util.Objects::nonNull)
                .toList();
        log.info("Synced {} matches from odds provider", saved.size());
        return saved;
    }

    /** Applies provider state (status, score, metadata) to known or new matches; returns how many were saved. */
    @Transactional
    public int upsertAll(List<ExternalMatchDto> fixtures) {
        return (int) fixtures.stream().map(this::upsertMatch).filter(java.util.Objects::nonNull).count();
    }

    @Transactional
    public void syncMatchResult(String externalId) {
        footballDataProvider.fetchMatchResult(externalId).ifPresent(this::applyResult);
    }

    @Transactional
    public void applyResult(ExternalMatchResultDto result) {
        matchRepository.findByExternalId(result.getExternalId()).ifPresent(match -> {
            if (match.getStatus() == MatchStatus.FINISHED
                    && match.getHomeScore() != null
                    && match.getHomeScore().equals(result.getHomeScore())
                    && match.getAwayScore() != null
                    && match.getAwayScore().equals(result.getAwayScore())) {
                scoringService.scoreFinishedMatch(match);
                return;
            }

            match.setHomeScore(result.getHomeScore());
            match.setAwayScore(result.getAwayScore());
            match.setResult(result.getResult());
            match.setStatus(MatchStatus.FINISHED);
            matchRepository.save(match);
            scoringService.scoreFinishedMatch(match);
        });
    }

    @Transactional
    public void scoreMatchIfNeeded(Match match) {
        scoringService.scoreFinishedMatch(match);
    }

    private Match upsertMatch(ExternalMatchDto dto) {
        java.util.Optional<Match> existing = matchRepository.findByExternalId(dto.getExternalId());
        if (existing.isEmpty() && dto.getStatus() != null
                && (dto.getStatus().isVoid() || dto.getStatus() == MatchStatus.POSTPONED)) {
            return null; // never import matches that are already off
        }
        Match match = existing.orElse(Match.builder()
                .externalId(dto.getExternalId())
                .status(MatchStatus.SCHEDULED)
                .build());
        if (match.getStatus() != null && match.getStatus().isVoid()) {
            return match; // cancelled/abandoned is final
        }

        if (match.getStatus() == MatchStatus.FINISHED
                && match.getHomeScore() != null
                && match.getAwayScore() != null
                && dto.getHomeScore() == null) {
            return match;
        }

        match.setHomeTeam(dto.getHomeTeam());
        match.setAwayTeam(dto.getAwayTeam());
        if (dto.getCompetitionExternalId() != null) {
            match.setCompetitionExternalId(dto.getCompetitionExternalId());
            match.setCompetitionName(dto.getCompetitionName());
            match.setCompetitionCountry(dto.getCompetitionCountry());
            match.setCompetitionSeason(dto.getCompetitionSeason());
        }
        if (dto.getHomeLogo() != null) {
            match.setHomeLogo(dto.getHomeLogo());
        }
        if (dto.getAwayLogo() != null) {
            match.setAwayLogo(dto.getAwayLogo());
        }
        match.setKickoffAt(dto.getKickoffAt());
        if (dto.getStatus() != null) {
            match.setStatus(dto.getStatus());
        }
        if (dto.getHomeScore() != null && dto.getAwayScore() != null) {
            match.setHomeScore(dto.getHomeScore());
            match.setAwayScore(dto.getAwayScore());
            match.setResult(dto.getResult());
        }
        Match saved = matchRepository.save(match);
        if ((saved.getStatus() == MatchStatus.FINISHED && saved.getResult() != null)
                || saved.getStatus().isVoid()) {
            scoringService.scoreFinishedMatch(saved);
        }
        return saved;
    }
}
