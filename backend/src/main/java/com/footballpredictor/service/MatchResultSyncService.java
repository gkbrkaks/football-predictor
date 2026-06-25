package com.footballpredictor.service;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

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

        Instant now = Instant.now();
        List<Match> pending = matchRepository.findByStatusNotAndKickoffAtBefore(MatchStatus.FINISHED, now);

        int synced = 0;
        for (Match match : pending) {
            if (match.getExternalId() == null) {
                continue;
            }
            if (footballDataProvider.fetchMatchResult(match.getExternalId()).isPresent()) {
                matchSyncService.syncMatchResult(match.getExternalId());
                synced++;
                log.info("Synced result for match {} ({})", match.getId(), match.getExternalId());
            }
        }

        scoreCatchUp();
        return synced;
    }

    private void scoreCatchUp() {
        for (Match match : matchRepository.findByStatus(MatchStatus.FINISHED)) {
            scoringService.scoreFinishedMatch(match);
        }
    }
}
