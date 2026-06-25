package com.footballpredictor.repository;

import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {
    List<Match> findByStatusOrderByKickoffAtAsc(MatchStatus status);
    List<Match> findByStatus(MatchStatus status);
    Optional<Match> findByExternalId(String externalId);
    List<Match> findByStatusNotAndKickoffAtBefore(MatchStatus status, Instant kickoffAt);
}
