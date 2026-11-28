package com.footballpredictor.service.football.apifootball;

import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.service.football.apifootball.ApiFootballDtos.OddsItem;
import com.footballpredictor.service.odds.OddsProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fetches odds with as few calls as possible: one /odds call per (league, season, date)
 * covers every fixture of that day; single matches use /odds?fixture=.
 */
@Component
@ConditionalOnProperty(name = "football.data.provider", havingValue = "api-football")
@RequiredArgsConstructor
public class ApiFootballOddsProvider implements OddsProvider {

    private final ApiFootballClient client;
    private final ApiFootballProperties properties;
    private final Clock clock;

    @Override
    public boolean isConfigured() {
        return client.isConfigured();
    }

    @Override
    public int batchSize() {
        return 50;
    }

    @Override
    public Map<String, List<OddsMarketGroupResponse>> fetchOdds(List<Match> matches) {
        Set<String> wanted = matches.stream().map(Match::getExternalId).collect(Collectors.toSet());
        Map<String, List<OddsMarketGroupResponse>> result = new LinkedHashMap<>();

        List<Match> singles = new ArrayList<>();
        Map<GroupKey, List<Match>> groups = new LinkedHashMap<>();
        for (Match match : matches) {
            if (match.getCompetitionExternalId() == null) {
                singles.add(match);
            } else {
                int season = match.getCompetitionSeason() != null
                        ? match.getCompetitionSeason()
                        : properties.resolveSeason(LocalDate.now(clock));
                GroupKey key = new GroupKey(match.getCompetitionExternalId(), season,
                        LocalDate.ofInstant(match.getKickoffAt(), ZoneOffset.UTC));
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(match);
            }
        }
        // a group with a single match is cheaper as a fixture lookup (no paging)
        groups.values().removeIf(group -> {
            if (group.size() == 1) {
                singles.add(group.get(0));
                return true;
            }
            return false;
        });

        for (Map.Entry<GroupKey, List<Match>> entry : groups.entrySet()) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("league", entry.getKey().league());
            params.put("season", entry.getKey().season());
            params.put("date", entry.getKey().date().toString());
            params.put("bookmaker", properties.getBookmakerId());
            collect(client.odds(params), wanted, result);
            if (properties.isFixtureFallback()) {
                // the league/date listing can miss fixtures (e.g. date boundary): ask for those directly
                entry.getValue().stream()
                        .filter(m -> !result.containsKey(m.getExternalId()))
                        .forEach(singles::add);
            }
        }
        for (Match match : singles) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("fixture", match.getExternalId());
            params.put("bookmaker", properties.getBookmakerId());
            collect(client.odds(params), wanted, result);
        }
        return result;
    }

    private static void collect(List<OddsItem> items, Set<String> wanted,
                                Map<String, List<OddsMarketGroupResponse>> result) {
        Set<String> seen = new HashSet<>();
        for (OddsItem item : items) {
            if (item.fixture() == null || item.fixture().id() == null) {
                continue;
            }
            String id = String.valueOf(item.fixture().id());
            if (wanted.contains(id) && seen.add(id)) {
                List<OddsMarketGroupResponse> markets = ApiFootballOddsParser.parse(item);
                if (!markets.isEmpty()) {
                    result.put(id, markets);
                }
            }
        }
    }

    private record GroupKey(String league, int season, LocalDate date) {}
}
