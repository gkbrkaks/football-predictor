package com.footballpredictor.service.football.apifootball;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.enums.SettlementResult;
import com.footballpredictor.service.OddsSelectionEvaluator;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Bet;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.BetValue;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Bookmaker;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.Envelope;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.FixtureRef;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.OddsItem;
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

        assertThat(byKey).doesNotContainKey("Bet365|Goals Over/Under First Half|0.5|over");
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
}
