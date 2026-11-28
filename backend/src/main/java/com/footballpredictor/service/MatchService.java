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
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatchService {

    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;
    private final DemoRoundService demoRoundService;
    private final OddsSyncService oddsSyncService;
    private final MatchOddsStore matchOddsStore;
    private final com.footballpredictor.config.ActiveDataProvider activeProvider;

    private final Optional<com.footballpredictor.service.football.apifootball.ApiFootballProperties> apiFootballProperties;

    /** Hide matches without odds from the bettable list (they cannot be put on a coupon). */
    @org.springframework.beans.factory.annotation.Value("${football.matches.list-only-with-odds:true}")
    private boolean listOnlyWithOdds = true;

    /** Bettable list: upcoming matches of the active provider within the odds window (+ ones live right now). */
    static final Duration UPCOMING_WINDOW = Duration.ofHours(72);
    static final Duration LIVE_LOOKBACK = Duration.ofHours(3);
    static final Duration HISTORY_WINDOW = Duration.ofDays(7);

    @Transactional(readOnly = true)
    public List<MatchResponse> listMatches(MatchStatus status, User user) {
        Instant now = Instant.now();
        List<MatchStatus> statuses;
        Instant from;
        Instant to;
        if (status == MatchStatus.SCHEDULED) {
            statuses = List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE);
            from = now.minus(LIVE_LOOKBACK);
            to = now.plus(UPCOMING_WINDOW);
        } else if (status == null) {
            statuses = List.of(MatchStatus.values());
            from = now.minus(HISTORY_WINDOW);
            to = now.plus(UPCOMING_WINDOW);
        } else {
            statuses = List.of(status);
            from = now.minus(HISTORY_WINDOW);
            to = now.plus(HISTORY_WINDOW);
        }
        List<Match> matches = matchRepository.findByDataProviderAndStatusInAndKickoffAtBetweenOrderByKickoffAtAsc(
                activeProvider.name(), statuses, from, to);

        if (status == MatchStatus.SCHEDULED) {
            List<Long> missingOddsIds = matches.stream()
                    .filter(m -> m.getStatus() == MatchStatus.SCHEDULED && m.getKickoffAt().isAfter(now))
                    .filter(m -> !matchOddsStore.hasOdds(m))
                    .map(Match::getId)
                    .toList();
            if (!missingOddsIds.isEmpty()) {
                oddsSyncService.syncMissingForMatchIds(missingOddsIds); // async, batched, with cooldown
            }
            if (listOnlyWithOdds) {
                // matches appear as soon as their odds arrive; live ones stay visible
                matches = matches.stream()
                        .filter(m -> m.getStatus() == MatchStatus.LIVE || matchOddsStore.hasOdds(m))
                        .toList();
            }
        }

        Map<Long, Prediction> predictions = user.getId() == null || user.getId() < 0 || matches.isEmpty()
                ? Map.of()
                : predictionRepository.findByUserAndMatchIdIn(user, matches.stream().map(Match::getId).toList())
                        .stream().collect(Collectors.toMap(p -> p.getMatch().getId(), p -> p, (a, b) -> a));

        return matches.stream()
                .map(match -> toResponse(match, Optional.ofNullable(predictions.get(match.getId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchResponse getMatch(Long id, User user) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException("Match not found", HttpStatus.NOT_FOUND));
        return toResponse(match, predictionRepository.findByUserAndMatchId(user, match.getId()));
    }

    private MatchResponse toResponse(Match match, Optional<Prediction> prediction) {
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
                .competitionId(match.getCompetitionExternalId())
                .competitionLogo(match.getCompetitionLogo())
                .competitionFlag(match.getCompetitionFlag())
                .competitionOrder(competitionOrder(match.getCompetitionExternalId()))
                .homeLogo(match.getHomeLogo())
                .awayLogo(match.getAwayLogo())
                .build();
    }

    /** Position of the league in football.data.api-football.priority-leagues (or the explicit league list). */
    private Integer competitionOrder(String competitionId) {
        if (competitionId == null || apiFootballProperties.isEmpty()) {
            return null;
        }
        int index = apiFootballProperties.get().displayOrder().indexOf(competitionId);
        return index >= 0 ? index : null;
    }

    private MlOddsSummaryResponse extractMlOdds(Match match) {
        return matchOddsStore.hasOdds(match) ? matchOddsStore.readMlOdds(match) : null;
    }
}
