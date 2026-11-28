package com.footballpredictor.repository;

import com.footballpredictor.entity.ActiveLeagueChange;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ActiveLeagueChangeRepository extends JpaRepository<ActiveLeagueChange, Long> {
    Optional<ActiveLeagueChange> findByUserAndLeagueType(User user, LeagueType leagueType);
}
