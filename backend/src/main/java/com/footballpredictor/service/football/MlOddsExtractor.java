package com.footballpredictor.service.football;

import com.footballpredictor.dto.response.MlOddsSummaryResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class MlOddsExtractor {

    private MlOddsExtractor() {}

    public static MlOddsSummaryResponse extract(List<OddsMarketGroupResponse> markets) {
        if (markets == null || markets.isEmpty()) {
            return MlOddsSummaryResponse.builder().marketCount(0).build();
        }

        List<OddsOptionResponse> mlOptions = markets.stream()
                .filter(MlOddsExtractor::isMlMarket)
                .flatMap(g -> g.getOptions().stream())
                .toList();

        return MlOddsSummaryResponse.builder()
                .home(bestOutcome(mlOptions, "home").orElse(null))
                .draw(bestOutcome(mlOptions, "draw").orElse(null))
                .away(bestOutcome(mlOptions, "away").orElse(null))
                .marketCount(markets.size())
                .build();
    }

    private static boolean isMlMarket(OddsMarketGroupResponse group) {
        if (group.getMarketName() == null) {
            return false;
        }
        String n = group.getMarketName().toLowerCase();
        return n.equals("ml") || n.contains("match result") || n.contains("1x2");
    }

    private static Optional<OddsOptionResponse> bestOutcome(List<OddsOptionResponse> options, String outcome) {
        return options.stream()
                .filter(o -> outcome.equalsIgnoreCase(o.getOutcome()))
                .max(Comparator.comparing(OddsOptionResponse::getOdds));
    }
}
