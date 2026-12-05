package com.ninetyduel.service.football.apifootball;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ninetyduel.dto.response.OddsMarketGroupResponse;
import com.ninetyduel.dto.response.OddsOptionResponse;
import com.ninetyduel.enums.SettlementResult;
import com.ninetyduel.service.OddsSelectionEvaluator;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Bet;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.BetValue;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Bookmaker;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.Envelope;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.FixtureRef;
import com.ninetyduel.service.football.apifootball.ApiFootballDtos.OddsItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ApiFootballOddsParserTest {

    private final OddsSelectionEvaluator evaluator = new OddsSelectionEvaluator();

    @Test
    void parsesSupportedMarketsAndDropsOthers() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JavaType type = mapper.getTypeFactory().constructParametricType(Envelope.class, OddsItem.class);
        Envelope<OddsItem> envelope = mapper.readValue(ApiFootballClientTest.json("apifootball/odds.json"), type);

        Map<String, OddsOptionResponse> byKey = flatten(ApiFootballOddsParser.parse(envelope.items().get(0)));

        assertThat(byKey.get("Bet365|Goals Over/Under First Half|0.5|over").getLabel()).startsWith("Üst (0.5)");
        assertThat(byKey.get("Bet365|Goals Over/Under|2.5|over").getOdds()).isEqualByComparingTo("1.85");
        assertThat(byKey.get("Bet365|Goals Over/Under|2.25|under").getLabel()).isEqualTo("Alt (2.25) @ 2.1");
        assertThat(byKey).containsKeys("Bet365|Exact Score||2-1", "Bet365|Double Chance||1x",
                "Bet365|Both Teams Score||yes");
    }

    @Test
    void perSideHandicapIsConvertedToHomePerspective() {
        // "Home -0.5" / "Away +0.5": away line is from the away team's perspective
        Map<String, OddsOptionResponse> byKey = flatten(ApiFootballOddsParser.parse(handicap("Home -0.5", "Away +0.5")));
        OddsOptionResponse away = byKey.get("Bet365|Asian Handicap|-0.5|away");
        assertThat(away).isNotNull();
        // 1-1: home -0.5 loses, so away (+0.5) wins
        assertThat(evaluator.settle(away.getMarketName(), away.getOutcome(), away.getLineValue(), 1, 1))
                .isEqualTo(SettlementResult.WON);
    }

    @Test
    void homePerspectiveHandicapIsKept() {
        // "Home -1" / "Away -1": both numbers describe the home line
        Map<String, OddsOptionResponse> byKey = flatten(ApiFootballOddsParser.parse(handicap("Home -1", "Away -1")));
        assertThat(byKey).containsKeys("Bet365|Asian Handicap|-1.0|home", "Bet365|Asian Handicap|-1.0|away");
        OddsOptionResponse away = byKey.get("Bet365|Asian Handicap|-1.0|away");
        assertThat(evaluator.settle(away.getMarketName(), away.getOutcome(), away.getLineValue(), 1, 1))
                .isEqualTo(SettlementResult.WON);
    }

    @Test
    void perSideHandicapWithLinesOnOneSideOnlyIsKept() {
        // real feeds often miss a line on one side: still clearly per-side
        Bet bet = new Bet(4L, "Asian Handicap", List.of(
                new BetValue("Home -0.5", "1.90"), new BetValue("Away +0.5", "1.95"),
                new BetValue("Home -1", "2.40"), new BetValue("Away +1", "1.55"),
                new BetValue("Home -1.5", "3.10")));
        Map<String, OddsOptionResponse> byKey = flatten(ApiFootballOddsParser.parse(
                new OddsItem(new FixtureRef(1L, null), null, null, List.of(new Bookmaker(8L, "Bet365", List.of(bet))))));
        assertThat(byKey).containsKeys("Bet365|Asian Handicap|-0.5|home", "Bet365|Asian Handicap|-0.5|away",
                "Bet365|Asian Handicap|-1.0|away", "Bet365|Asian Handicap|-1.5|home");
        // labels show each side's own line
        assertThat(byKey.get("Bet365|Asian Handicap|-0.5|home").getLabel()).isEqualTo("1 (-0.5) @ 1.9");
        assertThat(byKey.get("Bet365|Asian Handicap|-1.0|away").getLabel()).isEqualTo("2 (+1.0) @ 1.55");
    }

    @Test
    void ambiguousHandicapIsSkipped() {
        assertThat(ApiFootballOddsParser.parse(handicap("Home -1", "Away +0.5"))).isEmpty();
    }

    private static OddsItem handicap(String home, String away) {
        Bet bet = new Bet(4L, "Asian Handicap", List.of(new BetValue(home, "1.90"), new BetValue(away, "1.90")));
        return new OddsItem(new FixtureRef(1L, null), null, null, List.of(new Bookmaker(8L, "Bet365", List.of(bet))));
    }

    private static Map<String, OddsOptionResponse> flatten(List<OddsMarketGroupResponse> groups) {
        return groups.stream().flatMap(g -> g.getOptions().stream())
                .collect(Collectors.toMap(OddsOptionResponse::getKey, Function.identity()));
    }

    /** Values exactly as API-Football (Bet365) returns them; outcome -> label, and a settlement check. */
    @Test
    void parsesHalfAndCombinedMarkets() {
        OddsItem item = new OddsItem(null, null, null, List.of(new Bookmaker(8L, "Bet365", List.of(
                bet("HT/FT Double", "Home/Draw", "Draw/Away"),
                bet("Handicap Result", "Home -1", "Draw -1", "Away -1", "Home +1"),
                bet("Exact Goals Number", "0", "2", "more 7"),
                bet("Number Of Goals In Match", "Under 2 goals", "2 or 3 goals", "Over 3 goals"),
                bet("Result/Total Goals", "Home/Over 2.5", "Draw/Under 2.5"),
                bet("Total Goals/Both Teams To Score", "o/yes 2.5", "u/no 2.5"),
                bet("Winning Margin", "1 by 1", "2 by 4+", "Score Draw", "Draw"),
                bet("Highest Scoring Half", "1st Half", "2nd Half", "Draw"),
                bet("Results/Both Teams Score", "Home/Yes", "Away/No"),
                bet("Odd/Even", "Odd", "Even"),
                bet("Corners Over Under", "Over 8.5"),
                bet("Anytime Goal Scorer", "Somebody")))));
        Map<String, OddsOptionResponse> byKey = flatten(ApiFootballOddsParser.parse(item));

        assertThat(byKey.get("Bet365|HT/FT Double||home/draw").getLabel()).isEqualTo("1/X @ 2");
        assertThat(byKey.get("Bet365|Handicap Result|-1.0|draw").getLabel()).isEqualTo("X (-1) @ 2");
        assertThat(byKey.get("Bet365|Handicap Result|-1.0|away").getLabel()).isEqualTo("2 (+1) @ 2");
        assertThat(byKey).containsKeys("Bet365|Handicap Result|1.0|home",
                "Bet365|Exact Goals Number||0", "Bet365|Exact Goals Number||7+",
                "Bet365|Number Of Goals In Match||0..1", "Bet365|Number Of Goals In Match||2..3",
                "Bet365|Number Of Goals In Match||4+",
                "Bet365|Result/Total Goals|2.5|home/over", "Bet365|Result/Total Goals|2.5|draw/under",
                "Bet365|Total Goals/Both Teams To Score|2.5|over/yes",
                "Bet365|Total Goals/Both Teams To Score|2.5|under/no",
                "Bet365|Winning Margin||home:1", "Bet365|Winning Margin||away:4+",
                "Bet365|Winning Margin||score_draw", "Bet365|Winning Margin||no_score_draw",
                "Bet365|Highest Scoring Half||first", "Bet365|Highest Scoring Half||equal",
                "Bet365|Results/Both Teams Score||home/yes", "Bet365|Results/Both Teams Score||away/no",
                "Bet365|Odd/Even||odd");
        assertThat(byKey.keySet()).noneMatch(k -> k.contains("Corners") || k.contains("Scorer"));

        // every parsed option settles to a real result (never VOID) on a 2-1 match with a 1-0 half time
        var score = new OddsSelectionEvaluator.FinalScore(2, 1, 1, 0);
        byKey.values().forEach(o -> assertThat(evaluator.settle(o.getMarketName(), o.getOutcome(), o.getLineValue(), score))
                .as(o.getKey()).isNotEqualTo(SettlementResult.VOID));
        assertThat(evaluator.settle("HT/FT Double", "home/home", null, score)).isEqualTo(SettlementResult.WON);
        assertThat(evaluator.settle("Result/Total Goals", "home/over", "2.5", score)).isEqualTo(SettlementResult.WON);
        assertThat(evaluator.settle("Winning Margin", "home:1", null, score)).isEqualTo(SettlementResult.WON);
    }

    private static Bet bet(String name, String... values) {
        return new Bet(null, name, java.util.Arrays.stream(values).map(v -> new BetValue(v, "2.00")).toList());
    }
}
