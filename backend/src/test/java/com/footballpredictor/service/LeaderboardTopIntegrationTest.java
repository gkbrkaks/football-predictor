package com.footballpredictor.service;

import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.repository.UserScoreRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class LeaderboardTopIntegrationTest {

    @Autowired AuthService authService;
    @Autowired LeaderboardService leaderboardService;
    @Autowired GlobalLeagueService globalLeagueService;
    @Autowired UserRepository userRepository;
    @Autowired UserScoreRepository scoreRepository;

    @Test
    void showsTheTop100AndEveryoneElseStillGetsTheirRealRank() {
        Long globalId = globalLeagueService.getGlobalLeague().getId();
        List<User> players = new ArrayList<>();
        for (int i = 0; i < 103; i++) {
            User u = register("p" + i);
            players.add(u);
            // 100_000+: above every other player in the shared test database; i = 100 and 101 tie
            int points = 100_000 + (i == 101 ? 100 : i);
            UserScore score = scoreRepository.findGlobalAllTimeByUserId(u.getId(), globalId).orElseThrow();
            score.setTotalPoints(points);
            scoreRepository.save(score);
        }

        List<LeaderboardEntryResponse> top = leaderboardService.getLeaderboard(null, PeriodType.ALL_TIME, "");
        assertThat(top).hasSize(LeaderboardService.TOP_LIMIT);
        assertThat(top.get(0).getUserId()).isEqualTo(players.get(102).getId());
        assertThat(top.get(0).getRank()).isEqualTo(1);
        assertThat(top.get(99).getRank()).isEqualTo(100);

        // ties: same points, earlier account first, in the list and in the personal rank alike
        int idx1 = indexOf(top, players.get(100).getId());
        int idx2 = indexOf(top, players.get(101).getId());
        assertThat(idx1).isNotNegative().isLessThan(idx2);
        assertThat(leaderboardService.getMyRank(players.get(101), null, PeriodType.ALL_TIME, "").getRank())
                .isEqualTo(top.get(idx2).getRank());

        // the lowest of the 103 is outside the list but knows their rank
        User last = players.get(0);
        assertThat(top).noneMatch(e -> e.getUserId().equals(last.getId()));
        assertThat(leaderboardService.getMyRank(last, null, PeriodType.ALL_TIME, "").getRank()).isEqualTo(103);
    }

    @Test
    void newPlayerHasARankRightAway() {
        User fresh = register("fresh");
        assertThat(leaderboardService.getMyRank(fresh, null, PeriodType.ALL_TIME, "").getRank()).isNotNull().isPositive();
    }

    private static int indexOf(List<LeaderboardEntryResponse> list, Long userId) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).getUserId().equals(userId)) return i;
        return -1;
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }
}
