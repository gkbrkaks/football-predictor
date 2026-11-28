package com.footballpredictor.repository;

import com.footballpredictor.entity.MatchOdds;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchOddsRepository extends JpaRepository<MatchOdds, Long> {

    List<MatchOdds> findByMatchIdOrderBySortOrderAsc(Long matchId);

    Optional<MatchOdds> findByMatchIdAndSelectionKey(Long matchId, String selectionKey);
}
