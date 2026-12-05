package com.ninetyduel.service.football.apifootball;

import com.ninetyduel.dto.response.OddsMarketGroupResponse;
import com.ninetyduel.dto.response.OddsOptionResponse;
import com.ninetyduel.enums.MarketType;
import com.ninetyduel.enums.PredictionPick;
import com.ninetyduel.service.football.OddsOptionParser;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Bet;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.BetValue;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Bookmaker;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.OddsItem;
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
    private static final Pattern HANDICAP_3WAY = Pattern.compile("^(home|draw|away)\\s+([+-]?\\d+(?:\\.\\d+)?)$",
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
                List<OddsOptionResponse> options = switch (type.kind()) {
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

    private record Parsed(String outcome, String line, String display, PredictionPick pick) {
        Parsed(String outcome, String display) {
            this(outcome, null, display, null);
        }
    }

    private static List<OddsOptionResponse> simple(String bookmaker, Bet bet, MarketType type) {
        List<OddsOptionResponse> options = new ArrayList<>();
        for (BetValue value : bet.values()) {
            BigDecimal odds = odds(value);
            if (odds == null || value.value() == null) {
                continue;
            }
            Parsed parsed = parseValue(type, value.value().trim());
            if (parsed == null) {
                continue;
            }
            OddsOptionResponse option = option(bookmaker, bet.name(), parsed.outcome(), parsed.line(), null,
                    odds, parsed.pick());
            option.setLabel(parsed.display() + " @ " + odds.stripTrailingZeros().toPlainString());
            options.add(option);
        }
        return options;
    }

    /** Normalises one API-Football value ("Home", "Over 2.5", "Home/Draw", "more 7", ...); null = skip. */
    static Parsed parseValue(MarketType type, String raw) {
        String v = raw.toLowerCase(Locale.ROOT).trim();
        Matcher m;
        return switch (type.kind()) {
            case WINNER -> {
                boolean ml = type == MarketType.MATCH_WINNER;
                yield switch (v) {
                    case "home" -> new Parsed("home", null, "1", ml ? PredictionPick.H : null);
                    case "draw" -> new Parsed("draw", null, "X", ml ? PredictionPick.D : null);
                    case "away" -> new Parsed("away", null, "2", ml ? PredictionPick.A : null);
                    default -> null;
                };
            }
            case DOUBLE_CHANCE -> switch (v.replace(" ", "")) {
                case "home/draw" -> new Parsed("1x", "1X");
                case "home/away" -> new Parsed("12", "12");
                case "draw/away" -> new Parsed("x2", "X2");
                default -> null;
            };
            case DRAW_NO_BET, WIN_TO_NIL, WIN_BOTH_HALVES, WIN_EITHER_HALF, SCORE_BOTH_HALVES -> switch (v) {
                case "home" -> new Parsed("home", "1");
                case "away" -> new Parsed("away", "2");
                default -> null;
            };
            case OVER_UNDER -> {
                m = SIDE_LINE.matcher(raw);
                if (!m.matches() || !(m.group(1).equalsIgnoreCase("over") || m.group(1).equalsIgnoreCase("under"))) {
                    yield null;
                }
                String outcome = m.group(1).toLowerCase(Locale.ROOT);
                String line = normalizeLine(m.group(2));
                yield new Parsed(outcome, line, (outcome.equals("over") ? "Üst" : "Alt") + " (" + line + ")", null);
            }
            case BTTS, CLEAN_SHEET -> switch (v) {
                case "yes" -> new Parsed("yes", "Evet");
                case "no" -> new Parsed("no", "Hayır");
                default -> null;
            };
            case CORRECT_SCORE -> {
                m = SCORE.matcher(raw);
                yield m.matches() ? new Parsed(m.group(1) + "-" + m.group(2), m.group(1) + "-" + m.group(2)) : null;
            }
            case HANDICAP_RESULT -> {
                m = HANDICAP_3WAY.matcher(raw);
                if (!m.matches()) {
                    yield null;
                }
                String outcome = m.group(1).toLowerCase(Locale.ROOT);
                BigDecimal homeLine = new BigDecimal(m.group(2).replace("+", "")).stripTrailingZeros();
                if (homeLine.scale() > 0) {
                    yield null; // whole goals only
                }
                BigDecimal shown = outcome.equals("away") ? homeLine.negate() : homeLine;
                String side = switch (outcome) {
                    case "home" -> "1";
                    case "draw" -> "X";
                    default -> "2";
                };
                yield new Parsed(outcome, normalizeLine(homeLine.toPlainString()),
                        side + " (" + (shown.signum() > 0 ? "+" : "") + shown.toPlainString() + ")", null);
            }
            case ODD_EVEN -> switch (v) {
                case "odd" -> new Parsed("odd", "Tek");
                case "even" -> new Parsed("even", "Çift");
                default -> null;
            };
            case GOAL_COUNT -> {
                if ((m = Pattern.compile("^(\\d+)$").matcher(v)).matches()) {
                    yield new Parsed(m.group(1), m.group(1) + " gol");
                }
                if ((m = Pattern.compile("^more (\\d+)$").matcher(v)).matches()) {
                    yield new Parsed(m.group(1) + "+", m.group(1) + "+ gol");
                }
                if ((m = Pattern.compile("^under (\\d+) goals?$").matcher(v)).matches()) {
                    int max = Integer.parseInt(m.group(1)) - 1;
                    yield max < 0 ? null : new Parsed("0.." + max, max == 0 ? "0 gol" : "0-" + max + " gol");
                }
                if ((m = Pattern.compile("^(\\d+) or (\\d+) goals?$").matcher(v)).matches()) {
                    yield new Parsed(m.group(1) + ".." + m.group(2), m.group(1) + "-" + m.group(2) + " gol");
                }
                if ((m = Pattern.compile("^over (\\d+) goals?$").matcher(v)).matches()) {
                    int min = Integer.parseInt(m.group(1)) + 1;
                    yield new Parsed(min + "+", min + "+ gol");
                }
                yield null;
            }
            case RESULT_BTTS -> {
                String[] parts = v.split("/");
                if (parts.length != 2 || result(parts[0]) == null) {
                    yield null;
                }
                yield switch (parts[1].trim()) {
                    case "yes" -> new Parsed(parts[0] + "/yes", result(parts[0]) + " & KG Var");
                    case "no" -> new Parsed(parts[0] + "/no", result(parts[0]) + " & KG Yok");
                    default -> null;
                };
            }
            case RESULT_TOTAL -> {
                m = Pattern.compile("^(home|draw|away)/(over|under) (\\d+\\.5)$").matcher(v);
                if (!m.matches()) {
                    yield null;
                }
                String line = normalizeLine(m.group(3));
                yield new Parsed(m.group(1) + "/" + m.group(2), line,
                        result(m.group(1)) + " & " + line.replace('.', ',') + (m.group(2).equals("over") ? " Üst" : " Alt"), null);
            }
            case TOTAL_BTTS -> {
                m = Pattern.compile("^(o|u)/(yes|no) (\\d+\\.5)$").matcher(v);
                if (!m.matches()) {
                    yield null;
                }
                String line = normalizeLine(m.group(3));
                boolean over = m.group(1).equals("o");
                boolean yes = m.group(2).equals("yes");
                yield new Parsed((over ? "over" : "under") + "/" + m.group(2), line,
                        line.replace('.', ',') + (over ? " Üst" : " Alt") + (yes ? " & KG Var" : " & KG Yok"), null);
            }
            case WINNING_MARGIN -> {
                if (v.equals("score draw")) {
                    yield new Parsed("score_draw", "Gollü beraberlik");
                }
                if (v.equals("draw")) {
                    yield new Parsed("no_score_draw", "0-0 beraberlik");
                }
                m = Pattern.compile("^([12]) by (\\d+)(\\+?)$").matcher(v);
                if (!m.matches()) {
                    yield null;
                }
                String team = m.group(1).equals("1") ? "home" : "away";
                yield new Parsed(team + ":" + m.group(2) + m.group(3),
                        m.group(1) + " – " + m.group(2) + m.group(3) + " fark");
            }
            case HT_FT -> {
                String[] parts = v.split("/");
                if (parts.length != 2 || result(parts[0]) == null || result(parts[1]) == null) {
                    yield null;
                }
                yield new Parsed(parts[0].trim() + "/" + parts[1].trim(),
                        result(parts[0]) + "/" + result(parts[1]));
            }
            case HIGHEST_SCORING_HALF -> switch (v) {
                case "1st half" -> new Parsed("first", "1. Yarı");
                case "2nd half" -> new Parsed("second", "2. Yarı");
                case "draw" -> new Parsed("equal", "Eşit");
                default -> null;
            };
            case ASIAN_HANDICAP, NONE -> null;
        };
    }

    /** "home" / "draw" / "away" to 1 / X / 2; null for anything else. */
    private static String result(String value) {
        return switch (value.trim()) {
            case "home" -> "1";
            case "draw" -> "X";
            case "away" -> "2";
            default -> null;
        };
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
