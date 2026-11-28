package com.footballpredictor.repository;

import com.footballpredictor.entity.MatchOdds;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchOddsRepository extends JpaRepository<MatchOdds, Long> {

    List<MatchOdds> findByMatchIdOrderBySortOrderAsc(Long matchId);

    Optional<MatchOdds> findByMatchIdAndSelectionKey(Long matchId, String selectionKey);

    /** Odds are only needed until kickoff (coupon selections keep their own copy of the price). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            DELETE FROM MatchOdds o
            WHERE o.match.id IN (SELECT m.id FROM Match m WHERE m.kickoffAt < :before)
            """)
    int deleteForMatchesStartedBefore(@org.springframework.data.repository.query.Param("before") java.time.Instant before);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM MatchOdds o WHERE o.match.id IN :matchIds")
    int deleteForMatches(@org.springframework.data.repository.query.Param("matchIds") java.util.Collection<Long> matchIds);
}
