package com.footballpredictor.service.football.apifootball;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.service.football.OddsOptionParser;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Bet;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.BetValue;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Bookmaker;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.OddsItem;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts API-Football /odds bets into the game's option model.
 * Only markets in {@link MarketType} are kept; outcomes are normalised to the values the
 * settlement evaluator understands (home/draw/away, over/under, yes/no, 1x/12/x2, "2-1").
 */
@Slf4j
public final class ApiFootballOddsParser {

    private static final Pattern SIDE_LINE = Pattern.compile("^(home|away|over|under)\\s+([+-]?\\d+(?:\\.\\d+)?)$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SCORE = Pattern.compile("^(\\d+)\\s*[:-]\\s*(\\d+)$");

    private ApiFootballOddsParser() {}

    public static List<OddsMarketGroupResponse> parse(OddsItem item) {
        Map<String, List<OddsOptionResponse>> grouped = new LinkedHashMap<>();
        if (item == null || item.bookmakers() == null) {
            return List.of();
        }
        for (Bookmaker bookmaker : item.bookmakers()) {
            if (bookmaker.bets() == null || bookmaker.name() == null) {
                continue;
            }
            for (Bet bet : bookmaker.bets()) {
                MarketType type = MarketType.classify(bet.name());
                if (!type.isSupported() || bet.values() == null) {
                    continue;
                }
                List<OddsOptionResponse> options = switch (type) {
                    case ASIAN_HANDICAP -> asianHandicap(bookmaker.name(), bet);
                    default -> simple(bookmaker.name(), bet, type);
                };
                for (OddsOptionResponse option : options) {
                    List<OddsOptionResponse> list = grouped.computeIfAbsent(bet.name(), k -> new ArrayList<>());
                    if (list.stream().noneMatch(o -> o.getKey().equals(option.getKey()))) {
                        list.add(option);
                    }
                }
            }
        }
        return grouped.entrySet().stream()
                .map(e -> OddsMarketGroupResponse.builder().marketName(e.getKey()).options(e.getValue()).build())
                .toList();
    }

    private static List<OddsOptionResponse> simple(String bookmaker, Bet bet, MarketType type) {
        List<OddsOptionResponse> options = new ArrayList<>();
        for (BetValue value : bet.values()) {
            BigDecimal odds = odds(value);
            if (odds == null || value.value() == null) {
                continue;
            }
            String raw = value.value().trim();
            String v = raw.toLowerCase(Locale.ROOT);
            String outcome = null;
            String line = null;
            String side = null;
            PredictionPick pick = null;

            switch (type) {
                case MATCH_WINNER -> {
                    switch (v) {
                        case "home" -> { outcome = "home"; side = "1"; pick = PredictionPick.H; }
                        case "draw" -> { outcome = "draw"; side = "X"; pick = PredictionPick.D; }
                        case "away" -> { outcome = "away"; side = "2"; pick = PredictionPick.A; }
                        default -> { }
                    }
                }
                case DOUBLE_CHANCE -> {
                    switch (v.replace(" ", "")) {
                        case "home/draw" -> { outcome = "1x"; side = "1X"; }
                        case "home/away" -> { outcome = "12"; side = "12"; }
                        case "draw/away" -> { outcome = "x2"; side = "X2"; }
                        default -> { }
                    }
                }
                case OVER_UNDER -> {
                    Matcher m = SIDE_LINE.matcher(raw);
                    if (m.matches() && (m.group(1).equalsIgnoreCase("over") || m.group(1).equalsIgnoreCase("under"))) {
                        outcome = m.group(1).toLowerCase(Locale.ROOT);
                        line = normalizeLine(m.group(2));
                        side = outcome.equals("over") ? "Üst" : "Alt";
                    }
                }
                case BOTH_TEAMS_SCORE -> {
                    if (v.equals("yes")) { outcome = "yes"; side = "Evet"; }
                    if (v.equals("no")) { outcome = "no"; side = "Hayır"; }
                }
                case CORRECT_SCORE -> {
                    Matcher m = SCORE.matcher(raw);
                    if (m.matches()) {
                        outcome = m.group(1) + "-" + m.group(2);
                        side = outcome;
                    }
                }
                default -> { }
            }
            if (outcome == null) {
                continue;
            }
            options.add(option(bookmaker, bet.name(), outcome, line, side, odds, pick));
        }
        return options;
    }

    /**
     * Values look like "Home -1" / "Away +1". Whether the away number is from the away team's
     * perspective (per-side, "+1") or repeats the home line ("-1") is detected from the data:
     * the evaluator always expects the line from the home team's perspective.
     */
    private static List<OddsOptionResponse> asianHandicap(String bookmaker, Bet bet) {
        record Raw(String side, BigDecimal line, BigDecimal odds) {}
        List<Raw> raws = new ArrayList<>();
        Set<BigDecimal> homeLines = new HashSet<>();
        Set<BigDecimal> awayLines = new HashSet<>();
        for (BetValue value : bet.values()) {
            BigDecimal odds = odds(value);
            if (odds == null || value.value() == null) {
                continue;
            }
            Matcher m = SIDE_LINE.matcher(value.value().trim());
            if (!m.matches()) {
                continue;
            }
            String side = m.group(1).toLowerCase(Locale.ROOT);
            if (!side.equals("home") && !side.equals("away")) {
                continue;
            }
            BigDecimal line = new BigDecimal(m.group(2).replace("+", "")).stripTrailingZeros();
            raws.add(new Raw(side, line, odds));
            (side.equals("home") ? homeLines : awayLines).add(line);
        }

        // Decide the convention by which reading matches more non-zero lines; bookmakers often list a
        // line for only one side, so the two sets rarely match exactly.
        long perSideHits = awayLines.stream().filter(l -> l.signum() != 0)
                .filter(l -> homeLines.contains(l.negate().stripTrailingZeros())).count();
        long sameHits = awayLines.stream().filter(l -> l.signum() != 0).filter(homeLines::contains).count();
        boolean allZero = homeLines.stream().allMatch(l -> l.signum() == 0)
                && awayLines.stream().allMatch(l -> l.signum() == 0);
        boolean perSide = !allZero && perSideHits > sameHits;
        boolean homePerspective = !allZero && sameHits > perSideHits;
        if (!allZero && !perSide && !homePerspective) {
            log.warn("Skipping '{}' from {}: cannot determine handicap convention (home={}, away={})",
                    bet.name(), bookmaker, homeLines, awayLines);
            return List.of();
        }

        List<OddsOptionResponse> options = new ArrayList<>();
        for (Raw raw : raws) {
            BigDecimal homeLine = raw.side().equals("away") && perSide ? raw.line().negate() : raw.line();
            String line = normalizeLine(homeLine.toPlainString());
            String side = raw.side().equals("home") ? "1" : "2";
            OddsOptionResponse option = option(bookmaker, bet.name(), raw.side(), line, side, raw.odds(), null);
            // the stored line is the home team's; the label shows each side's own line ("2 (+1.5)")
            BigDecimal ownLine = raw.side().equals("home") ? homeLine : homeLine.negate();
            String shown = (ownLine.signum() > 0 ? "+" : "") + normalizeLine(ownLine.toPlainString());
            option.setLabel(side + " (" + shown + ") @ " + raw.odds().stripTrailingZeros().toPlainString());
            options.add(option);
        }
        return options;
    }

    private static OddsOptionResponse option(String bookmaker, String market, String outcome, String line,
                                             String side, BigDecimal odds, PredictionPick pick) {
        String label = (line != null ? side + " (" + line + ")" : side) + " @ " + odds.stripTrailingZeros().toPlainString();
        return OddsOptionResponse.builder()
                .key(OddsOptionParser.selectionKey(bookmaker, market, line, outcome))
                .bookmaker(bookmaker)
                .marketName(market)
                .label(label)
                .outcome(outcome)
                .lineValue(line)
                .odds(odds)
                .pick(pick)
                .build();
    }

    private static String normalizeLine(String line) {
        BigDecimal value = new BigDecimal(line.replace("+", "")).stripTrailingZeros();
        if (value.scale() < 1) {
            value = value.setScale(1);
        }
        return value.toPlainString();
    }

    private static BigDecimal odds(BetValue value) {
        if (value == null || value.odd() == null) {
            return null;
        }
        try {
            BigDecimal odds = new BigDecimal(value.odd().trim());
            return odds.compareTo(BigDecimal.ONE) > 0 ? odds : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
