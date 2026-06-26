package com.footballpredictor.repository;

import com.footballpredictor.entity.Season;
import com.footballpredictor.entity.SeasonReward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeasonRewardRepository extends JpaRepository<SeasonReward, Long> {
    List<SeasonReward> findBySeasonOrderByRankFromAsc(Season season);
}
