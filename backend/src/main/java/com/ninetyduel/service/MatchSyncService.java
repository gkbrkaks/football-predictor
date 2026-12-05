package com.ninetyduel.service;

import com.ninetyduel.config.ActiveDataProvider;
import com.ninetyduel.entity.Match;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.repository.MatchRepository;
import com.ninetyduel.service.football.ExternalMatchDto;
import com.ninetyduel.service.football.ExternalMatchResultDto;
import com.ninetyduel.service.football.FootballDataProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Slf4j
public class MatchSyncService {

    /** Upserts are committed in chunks so a large sync never holds one huge transaction. */
    static final int UPSERT_CHUNK = 200;

    private final FootballDataProvider footballDataProvider;
    private final MatchRepository matchRepository;
    private final ScoringService scoringService;
    private final ActiveDataProvider activeProvider;
    private final TransactionTemplate tx;
    private final int daysAhead;

    public MatchSyncService(FootballDataProvider footballDataProvider,
                            MatchRepository matchRepository,
                            ScoringService scoringService,
                            ActiveDataProvider activeProvider,
                            PlatformTransactionManager transactionManager,
                            @Value("${football.sync.days-ahead:7}") int daysAhead) {
        this.footballDataProvider = footballDataProvider;
        this.matchRepository = matchRepository;
        this.scoringService = scoringService;
        this.activeProvider = activeProvider;
        this.tx = new TransactionTemplate(transactionManager);
        this.daysAhead = daysAhead;
    }

    /** Fetches fixtures (outside any transaction) and upserts them in small committed chunks. */
    public int syncUpcomingMatches() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<ExternalMatchDto> external = footballDataProvider.fetchUpcomingMatches(today, today.plusDays(daysAhead));
        int saved = upsertAll(external);
        log.info("Fixtures sync: {} of {} fixtures saved", saved, external.size());
        return saved;
    }

    /** Applies provider state (status, score, metadata) to known or new matches; returns how many were saved. */
    public int upsertAll(List<ExternalMatchDto> fixtures) {
        int saved = 0;
        for (int i = 0; i < fixtures.size(); i += UPSERT_CHUNK) {
            List<ExternalMatchDto> chunk = fixtures.subList(i, Math.min(fixtures.size(), i + UPSERT_CHUNK));
            Integer count = tx.execute(status ->
                    (int) chunk.stream().map(this::upsertMatch).filter(Objects::nonNull).count());
            saved += count != null ? count : 0;
        }
        return saved;
    }

    public void syncMatchResult(String externalId) {
        footballDataProvider.fetchMatchResult(externalId).ifPresent(this::applyResult);
    }

    @Transactional
    public void applyResult(ExternalMatchResultDto result) {
        findOwn(result.getExternalId()).ifPresent(match -> {
            if (match.getStatus() == MatchStatus.FINISHED
                    && match.getHomeScore() != null
                    && match.getHomeScore().equals(result.getHomeScore())
                    && match.getAwayScore() != null
                    && match.getAwayScore().equals(result.getAwayScore())
                    && (result.getHtHomeScore() == null || match.getHtHomeScore() != null)) {
                scoringService.scoreFinishedMatch(match);
                return;
            }

            match.setHomeScore(result.getHomeScore());
            match.setAwayScore(result.getAwayScore());
            match.setResult(result.getResult());
            if (result.getHtHomeScore() != null && result.getHtAwayScore() != null) {
                match.setHtHomeScore(result.getHtHomeScore());
                match.setHtAwayScore(result.getHtAwayScore());
            }
            match.setStatus(MatchStatus.FINISHED);
            matchRepository.save(match);
            scoringService.scoreFinishedMatch(match);
        });
    }

    @Transactional
    public void scoreMatchIfNeeded(Match match) {
        scoringService.scoreFinishedMatch(match);
    }

    /** Only matches owned by the active provider: ids of other providers are a different namespace. */
    public Optional<Match> findOwn(String externalId) {
        return matchRepository.findByDataProviderAndExternalId(activeProvider.name(), externalId);
    }

    private Match upsertMatch(ExternalMatchDto dto) {
        Optional<Match> existing = findOwn(dto.getExternalId());
        if (existing.isEmpty() && dto.getStatus() != null
                && (dto.getStatus().isVoid() || dto.getStatus() == MatchStatus.POSTPONED)) {
            return null; // never import matches that are already off
        }
        Match match = existing.orElse(Match.builder()
                .externalId(dto.getExternalId())
                .dataProvider(activeProvider.name())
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
            match.setCompetitionLogo(dto.getCompetitionLogo());
            match.setCompetitionFlag(dto.getCompetitionFlag());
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
        if (dto.getHtHomeScore() != null && dto.getHtAwayScore() != null) {
            match.setHtHomeScore(dto.getHtHomeScore());
            match.setHtAwayScore(dto.getHtAwayScore());
        }
        Match saved = matchRepository.save(match);
        if ((saved.getStatus() == MatchStatus.FINISHED && saved.getResult() != null)
                || saved.getStatus().isVoid()) {
            scoringService.scoreFinishedMatch(saved);
        }
        return saved;
    }
}
