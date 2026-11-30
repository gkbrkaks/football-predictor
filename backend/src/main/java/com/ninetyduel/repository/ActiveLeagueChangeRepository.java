package com.ninetyduel.repository;

import com.ninetyduel.entity.ActiveLeagueChange;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ActiveLeagueChangeRepository extends JpaRepository<ActiveLeagueChange, Long> {
    Optional<ActiveLeagueChange> findByUserAndLeagueType(User user, LeagueType leagueType);
}
