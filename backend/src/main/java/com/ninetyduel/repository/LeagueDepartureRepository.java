package com.ninetyduel.repository;

import com.ninetyduel.entity.League;
import com.ninetyduel.entity.LeagueDeparture;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueDepartureReason;
import com.ninetyduel.enums.LeagueType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface LeagueDepartureRepository extends JpaRepository<LeagueDeparture, Long> {

    boolean existsByLeagueAndUserAndReason(League league, User user, LeagueDepartureReason reason);

    boolean existsByLeagueAndUserAndReasonAndCreatedAtAfter(
            League league, User user, LeagueDepartureReason reason, Instant after);

    List<LeagueDeparture> findByUserAndLeagueTypeAndReasonAndCreatedAtAfterOrderByCreatedAtDesc(
            User user, LeagueType leagueType, LeagueDepartureReason reason, Instant after);
}
