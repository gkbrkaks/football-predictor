package com.footballpredictor.service;

import com.footballpredictor.dto.response.MatchResponse;
import com.footballpredictor.dto.response.MlOddsSummaryResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.Prediction;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.repository.PredictionRepository;
import com.footballpredictor.service.odds.MatchOddsStore;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class MatchService {

    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;
    private final DemoRoundService demoRoundService;
    private final OddsSyncService oddsSyncService;
    private final MatchOddsStore matchOddsStore;

    @Transactional(readOnly = true)
    public List<MatchResponse> listMatches(MatchStatus status, User user) {
        List<Match> matches;
        if (status == null) {
            matches = matchRepository.findAll();
        } else if (status == MatchStatus.SCHEDULED) {
            matches = Stream.of(MatchStatus.SCHEDULED, MatchStatus.LIVE)
                    .flatMap(s -> matchRepository.findByStatusOrderByKickoffAtAsc(s).stream())
                    .sorted(Comparator.comparing(Match::getKickoffAt))
                    .toList();
        } else {
            matches = matchRepository.findByStatusOrderByKickoffAtAsc(status);
        }

        if (status == MatchStatus.SCHEDULED) {
            Instant cutoff = Instant.now().plus(72, ChronoUnit.HOURS);
            matches = matches.stream()
                    .filter(m -> !m.getKickoffAt().isAfter(cutoff))
                    .toList();
            List<Long> missingOddsIds = matches.stream()
                    .filter(m -> !matchOddsStore.hasOdds(m))
                    .limit(10)
                    .map(Match::getId)
                    .toList();
            oddsSyncService.syncMissingForMatchIds(missingOddsIds);
        }

        return matches.stream().map(match -> toResponse(match, user)).toList();
    }

    @Transactional(readOnly = true)
    public MatchResponse getMatch(Long id, User user) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException("Match not found", HttpStatus.NOT_FOUND));
        return toResponse(match, user);
    }

    private MatchResponse toResponse(Match match, User user) {
        Optional<Prediction> prediction = predictionRepository.findByUserAndMatchId(user, match.getId());
        boolean locked = prediction.map(Prediction::isSubmitted).orElse(false)
                && !demoRoundService.isBettingOpen();
        if (!demoRoundService.isEnabled()) {
            locked = match.hasStarted() || prediction.map(Prediction::isLocked).orElse(false);
        }

        return MatchResponse.builder()
                .id(match.getId())
                .homeTeam(match.getHomeTeam())
                .awayTeam(match.getAwayTeam())
                .kickoffAt(match.getKickoffAt())
                .status(match.getStatus())
                .homeScore(match.getHomeScore())
                .awayScore(match.getAwayScore())
                .result(match.getResult())
                .userPick(prediction.filter(Prediction::isSubmitted).map(Prediction::getPick).orElse(null))
                .predictionLocked(locked)
                .submitted(prediction.map(Prediction::isSubmitted).orElse(false))
                .mlOdds(extractMlOdds(match))
                .competitionName(match.getCompetitionName())
                .competitionCountry(match.getCompetitionCountry())
                .homeLogo(match.getHomeLogo())
                .awayLogo(match.getAwayLogo())
                .build();
    }

    private MlOddsSummaryResponse extractMlOdds(Match match) {
        return matchOddsStore.hasOdds(match) ? matchOddsStore.readMlOdds(match) : null;
    }
}
