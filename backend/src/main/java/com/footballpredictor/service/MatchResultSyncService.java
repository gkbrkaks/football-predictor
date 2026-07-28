package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.ExternalMatchResultDto;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchResultSyncService {

    private final MatchRepository matchRepository;
    private final MatchSyncService matchSyncService;
    private final FootballDataProvider footballDataProvider;
    private final PredictionService predictionService;
    private final ScoringService scoringService;

    @Transactional
    public int syncPendingResults() {
        predictionService.lockStartedMatches();

        LocalDate today = LocalDate.now();
        List<ExternalMatchResultDto> finished = footballDataProvider.fetchFinishedMatches(
                today.minusDays(3), today);

        Set<String> syncedIds = new HashSet<>();
        for (ExternalMatchResultDto result : finished) {
            matchRepository.findByExternalId(result.getExternalId()).ifPresent(match -> {
                boolean needsUpdate = match.getStatus() != MatchStatus.FINISHED
                        || match.getResult() == null
                        || match.getHomeScore() == null;
                if (needsUpdate) {
                    matchSyncService.applyResult(result);
                    syncedIds.add(result.getExternalId());
                    log.info("Synced result for match {} ({})", match.getId(), result.getExternalId());
                }
            });
        }

        scoreCatchUp();
        return syncedIds.size();
    }

    private void scoreCatchUp() {
        for (Match match : matchRepository.findByStatus(MatchStatus.FINISHED)) {
            scoringService.scoreFinishedMatch(match);
        }
    }
}
