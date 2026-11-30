package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /** Row lock while checking the member limit, so two players joining at once cannot both take the last seat. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM League l WHERE l.id = :id")
    Optional<League> lockById(@Param("id") Long id);
}
