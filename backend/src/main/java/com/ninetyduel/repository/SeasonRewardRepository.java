package com.ninetyduel.repository;

import com.ninetyduel.entity.Season;
import com.ninetyduel.entity.SeasonReward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeasonRewardRepository extends JpaRepository<SeasonReward, Long> {
    List<SeasonReward> findBySeasonOrderByRankFromAsc(Season season);
}
