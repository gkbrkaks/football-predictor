package com.ninetyduel.service.odds;

import com.ninetyduel.dto.response.OddsMarketGroupResponse;
import com.ninetyduel.entity.Match;

import java.util.List;
import java.util.Map;

/** Source of pre-match odds. Implementations decide how to batch requests to respect their quota. */
public interface OddsProvider {

    boolean isConfigured();

    /** Max matches handed to a single {@link #fetchOdds(List)} call. */
    int batchSize();

    /**
     * @return parsed markets keyed by {@link Match#getExternalId()}; matches without odds are absent.
     *         Only markets the game can settle should be returned.
     */
    Map<String, List<OddsMarketGroupResponse>> fetchOdds(List<Match> matches);
}
