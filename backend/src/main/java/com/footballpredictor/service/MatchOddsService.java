package com.footballpredictor.service;

import com.footballpredictor.dto.response.MatchOddsResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@Slf4j
public class MatchOddsService {

    private final MatchRepository matchRepository;
    private final OddsSyncService oddsSyncService;

    @Transactional(readOnly = true)
    public MatchOddsResponse getMatchOdds(Long matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException("Match not found", HttpStatus.NOT_FOUND));

        if (match.getExternalId() == null || match.getExternalId().isBlank()) {
            throw new ApiException("Maç için harici ID bulunamadı", HttpStatus.BAD_REQUEST);
        }

        List<OddsMarketGroupResponse> markets = oddsSyncService.readMarkets(match);
        if (markets.isEmpty()) {
            oddsSyncService.scheduleOddsFetch(matchId);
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
