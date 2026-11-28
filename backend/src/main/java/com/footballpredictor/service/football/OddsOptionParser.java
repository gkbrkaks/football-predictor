package com.footballpredictor.service.football;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.service.football.oddsapi.OddsEventOdds;
import com.footballpredictor.service.football.oddsapi.OddsMarket;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OddsOptionParser {

    private static final List<String> OUTCOME_KEYS = List.of(
            "home", "away", "draw", "over", "under", "yes", "no"
    );

    public List<OddsMarketGroupResponse> parse(OddsEventOdds data) {
        Map<String, List<OddsOptionResponse>> grouped = new LinkedHashMap<>();

        if (data.getBookmakers() == null) {
            return List.of();
        }

        for (var bookmakerEntry : data.getBookmakers().entrySet()) {
            String bookmaker = bookmakerEntry.getKey();
            List<OddsMarket> markets = bookmakerEntry.getValue();
            if (markets == null) {
                continue;
            }

            for (int marketIndex = 0; marketIndex < markets.size(); marketIndex++) {
                OddsMarket market = markets.get(marketIndex);
                if (market.getName() == null || market.getOdds() == null) {
                    continue;
                }
                if (!MarketType.classify(market.getName()).isSupported()) {
                    continue; // only offer markets we can settle correctly
                }

                for (int lineIndex = 0; lineIndex < market.getOdds().size(); lineIndex++) {
                    Map<String, Object> line = market.getOdds().get(lineIndex);
                    String lineValue = extractLineValue(line);
                    parseLine(grouped, bookmaker, market.getName(), marketIndex, lineIndex, line, lineValue);
                }
            }
        }

        return grouped.entrySet().stream()
                .map(e -> OddsMarketGroupResponse.builder()
                        .marketName(e.getKey())
                        .options(e.getValue())
                        .build())
                .toList();
    }

    private void parseLine(Map<String, List<OddsOptionResponse>> grouped,
                           String bookmaker, String marketName,
                           int marketIndex, int lineIndex,
                           Map<String, Object> line, String lineValue) {
        for (String outcome : OUTCOME_KEYS) {
            if (!line.containsKey(outcome)) {
                continue;
            }
            BigDecimal odds = toBigDecimal(line.get(outcome));
            if (odds == null || odds.compareTo(BigDecimal.ONE) <= 0) {
                continue;
            }

            String label = buildLabel(marketName, outcome, lineValue, odds);
            String key = selectionKey(bookmaker, marketName, lineValue, outcome);

            OddsOptionResponse option = OddsOptionResponse.builder()
                    .key(key)
                    .bookmaker(bookmaker)
                    .marketName(marketName)
                    .label(label)
                    .outcome(outcome)
                    .lineValue(lineValue)
                    .odds(odds)
                    .pick(mapPick(marketName, outcome))
                    .build();

            addIfAbsent(grouped, marketName, option);
        }

        parseCorrectScoreLines(grouped, bookmaker, marketName, marketIndex, lineIndex, line);
    }

    private void parseCorrectScoreLines(Map<String, List<OddsOptionResponse>> grouped,
                                        String bookmaker, String marketName,
                                        int marketIndex, int lineIndex,
                                        Map<String, Object> line) {
        if (!isCorrectScoreMarket(marketName)) {
            return;
        }

        for (var entry : line.entrySet()) {
            String key = entry.getKey();
            if (OUTCOME_KEYS.contains(key) || "hdp".equals(key) || "max".equals(key)) {
                continue;
            }
            if (!key.matches("\\d+-\\d+")) {
                continue;
            }
            BigDecimal odds = toBigDecimal(entry.getValue());
            if (odds == null || odds.compareTo(BigDecimal.ONE) <= 0) {
                continue;
            }

            String selectionKey = selectionKey(bookmaker, marketName, null, key);

            OddsOptionResponse option = OddsOptionResponse.builder()
                    .key(selectionKey)
                    .bookmaker(bookmaker)
                    .marketName(marketName)
                    .label(key + " @ " + odds)
                    .outcome(key)
                    .lineValue(key)
                    .odds(odds)
                    .build();

            addIfAbsent(grouped, marketName, option);
        }
    }

    /** Stable across refreshes: does not depend on the position of the market/line in the provider payload. */
    public static String selectionKey(String bookmaker, String marketName, String lineValue, String outcome) {
        return String.join("|", bookmaker, marketName, lineValue == null ? "" : lineValue, outcome);
    }

    private void addIfAbsent(Map<String, List<OddsOptionResponse>> grouped, String marketName,
                             OddsOptionResponse option) {
        List<OddsOptionResponse> options = grouped.computeIfAbsent(marketName, k -> new ArrayList<>());
        if (options.stream().noneMatch(o -> o.getKey().equals(option.getKey()))) {
            options.add(option);
        }
    }

    private String extractLineValue(Map<String, Object> line) {
        if (line.containsKey("hdp")) {
            return String.valueOf(line.get("hdp"));
        }
        if (line.containsKey("max")) {
            return String.valueOf(line.get("max"));
        }
        return null;
    }

    private String buildLabel(String marketName, String outcome, String lineValue, BigDecimal odds) {
        String side = switch (outcome) {
            case "home" -> "1";
            case "away" -> "2";
            case "draw" -> "X";
            case "over" -> "Üst";
            case "under" -> "Alt";
            case "yes" -> "Evet";
            case "no" -> "Hayır";
            default -> outcome;
        };

        if (lineValue != null && !lineValue.isBlank()) {
            return side + " (" + lineValue + ") @ " + odds;
        }
        return side + " @ " + odds;
    }

    private PredictionPick mapPick(String marketName, String outcome) {
        if (!isMlMarket(marketName)) {
            return null;
        }
        return switch (outcome) {
            case "home" -> PredictionPick.H;
            case "draw" -> PredictionPick.D;
            case "away" -> PredictionPick.A;
            default -> null;
        };
    }

    private boolean isMlMarket(String marketName) {
        return MarketType.classify(marketName) == MarketType.MATCH_WINNER;
    }

    private boolean isCorrectScoreMarket(String marketName) {
        return MarketType.classify(marketName) == MarketType.CORRECT_SCORE;
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
