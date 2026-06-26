package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeagueRepository extends JpaRepository<League, Long> {
    Optional<League> findFirstByActiveTrueOrderByIdAsc();
    Optional<League> findByInviteCode(String inviteCode);
    List<League> findByLeagueTypeAndActiveTrue(LeagueType leagueType);
    Optional<League> findFirstByLeagueTypeAndActiveTrue(LeagueType leagueType);
}
