package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeagueRepository extends JpaRepository<League, Long> {
    Optional<League> findFirstByActiveTrueOrderByIdAsc();
    Optional<League> findByInviteCode(String inviteCode);
    List<League> findByLeagueTypeAndActiveTrue(LeagueType leagueType);

    List<League> findByOwner(User owner);
    Optional<League> findFirstByLeagueTypeAndActiveTrue(LeagueType leagueType);

    boolean existsByOwnerAndLeagueType(User owner, LeagueType leagueType);

    Optional<League> findFirstByOwnerAndLeagueType(User owner, LeagueType leagueType);
}
