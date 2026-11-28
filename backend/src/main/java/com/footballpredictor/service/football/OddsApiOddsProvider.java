package com.footballpredictor.service.football;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.service.football.oddsapi.OddsEventOdds;
import com.footballpredictor.service.odds.OddsProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "odds-api")
@RequiredArgsConstructor
public class OddsApiOddsProvider implements OddsProvider {

    private final OddsApiClient client;
    private final OddsOptionParser parser;

    @Override
    public boolean isConfigured() {
        return client.isConfigured();
    }

    @Override
    public int batchSize() {
        return 10; // /odds/multi limit
    }

    @Override
    public Map<String, List<OddsMarketGroupResponse>> fetchOdds(List<Match> matches) {
        List<String> ids = matches.stream().map(Match::getExternalId).toList();
        Map<String, List<OddsMarketGroupResponse>> result = new LinkedHashMap<>();
        if (ids.size() == 1) {
            client.fetchOdds(ids.get(0)).ifPresent(odds -> result.put(ids.get(0), parser.parse(odds)));
            return result;
        }
        for (OddsEventOdds odds : client.fetchOddsMulti(ids)) {
            if (odds.getId() != null) {
                result.put(String.valueOf(odds.getId()), parser.parse(odds));
            }
        }
        return result;
    }
}
