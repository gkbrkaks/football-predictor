package com.footballpredictor.repository;

import com.footballpredictor.entity.League;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeagueRepository extends JpaRepository<League, Long> {
    Optional<League> findFirstByActiveTrueOrderByIdAsc();
}
