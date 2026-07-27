package com.footballpredictor.repository;

import com.footballpredictor.entity.LeagueInvitation;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueInvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LeagueInvitationRepository extends JpaRepository<LeagueInvitation, Long> {

    List<LeagueInvitation> findByInvitedAndStatusOrderByCreatedAtDesc(
            User invited, LeagueInvitationStatus status);

    Optional<LeagueInvitation> findByLeagueAndInvitedAndStatus(
            League league, User invited, LeagueInvitationStatus status);

    long countByInvitedAndStatus(User invited, LeagueInvitationStatus status);

    @Query("""
            SELECT li FROM LeagueInvitation li
            WHERE li.league.id = :leagueId AND li.invited.id = :invitedId AND li.status = 'PENDING'
            """)
    Optional<LeagueInvitation> findPending(@Param("leagueId") Long leagueId, @Param("invitedId") Long invitedId);
}
