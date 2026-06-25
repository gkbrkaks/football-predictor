package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.UserScore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserScoreRepository extends JpaRepository<UserScore, Long> {
    Optional<UserScore> findByUserId(Long userId);
    List<UserScore> findByLeagueOrderByTotalPointsDesc(League league);
}
