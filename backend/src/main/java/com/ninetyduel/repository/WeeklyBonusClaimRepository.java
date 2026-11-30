package com.ninetyduel.repository;

import com.ninetyduel.entity.Season;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.WeeklyBonusClaim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WeeklyBonusClaimRepository extends JpaRepository<WeeklyBonusClaim, Long> {
    Optional<WeeklyBonusClaim> findByUserAndSeasonAndMatchWeek(User user, Season season, int matchWeek);
    boolean existsByUserAndSeasonAndMatchWeek(User user, Season season, int matchWeek);
}
