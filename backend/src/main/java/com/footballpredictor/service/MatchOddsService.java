package com.footballpredictor.service;

import com.footballpredictor.dto.response.MatchOddsResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.service.odds.MatchOddsStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchOddsService {

    private final MatchRepository matchRepository;
    private final MatchOddsStore matchOddsStore;
    private final Optional<OddsSyncService> oddsSyncService;

    @Transactional(readOnly = true)
    public MatchOddsResponse getMatchOdds(Long matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException("Match not found", HttpStatus.NOT_FOUND));

        if (match.getExternalId() == null || match.getExternalId().isBlank()) {
            throw new ApiException("Maç için harici ID bulunamadı", HttpStatus.BAD_REQUEST);
        }

        List<OddsMarketGroupResponse> markets = matchOddsStore.readMarkets(match);
        if (markets.isEmpty()) {
            oddsSyncService.ifPresent(service -> service.scheduleOddsFetch(matchId));
        }

        return MatchOddsResponse.builder()
                .matchId(match.getId())
                .eventId(match.getExternalId())
                .home(match.getHomeTeam())
                .away(match.getAwayTeam())
                .markets(markets)
                .build();
    }
}
