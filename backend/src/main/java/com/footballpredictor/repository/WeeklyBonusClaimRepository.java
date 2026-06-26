package com.footballpredictor.repository;

import com.footballpredictor.entity.Season;
import com.footballpredictor.entity.User;
import com.footballpredictor.entity.WeeklyBonusClaim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WeeklyBonusClaimRepository extends JpaRepository<WeeklyBonusClaim, Long> {
    Optional<WeeklyBonusClaim> findByUserAndSeasonAndMatchWeek(User user, Season season, int matchWeek);
    boolean existsByUserAndSeasonAndMatchWeek(User user, Season season, int matchWeek);
}
