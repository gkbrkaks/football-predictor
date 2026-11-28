package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.LeagueMember;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueMemberRole;
import com.footballpredictor.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeagueMemberRepository extends JpaRepository<LeagueMember, Long> {
    List<LeagueMember> findByUser(User user);
    List<LeagueMember> findByLeague(League league);
    Optional<LeagueMember> findByLeagueAndUser(League league, User user);
    boolean existsByLeagueAndUser(League league, User user);
    long countByLeague(League league);
    Optional<LeagueMember> findByLeagueAndRole(League league, LeagueMemberRole role);

    boolean existsByUserAndLeague_LeagueType(User user, LeagueType leagueType);

    long countByUserAndLeague_LeagueTypeAndLeague_ActiveTrue(User user, LeagueType leagueType);

    List<LeagueMember> findByUserAndLeague_LeagueTypeOrderByJoinedAtAsc(User user, LeagueType leagueType);

    Optional<LeagueMember> findFirstByUserAndLeague_LeagueType(User user, LeagueType leagueType);
}
