package com.footballpredictor.service;

import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.UserScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private final UserScoreRepository userScoreRepository;
    private final LeagueRepository leagueRepository;

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> getLeaderboard() {
        League league = leagueRepository.findFirstByActiveTrueOrderByIdAsc().orElseThrow();
        List<UserScore> scores = userScoreRepository.findByLeagueOrderByTotalPointsDesc(league);

        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        int rank = 1;
        for (UserScore score : scores) {
            entries.add(LeaderboardEntryResponse.builder()
                    .rank(rank++)
                    .userId(score.getUser().getId())
                    .username(score.getUser().getUsername())
                    .totalPoints(score.getTotalPoints())
                    .build());
        }
        return entries;
    }

    @Transactional
    public void recalculateRanks() {
        League league = leagueRepository.findFirstByActiveTrueOrderByIdAsc().orElseThrow();
        List<UserScore> scores = userScoreRepository.findByLeagueOrderByTotalPointsDesc(league);

        int rank = 1;
        for (UserScore score : scores) {
            score.setRank(rank++);
        }
        userScoreRepository.saveAll(scores);
    }
}
