package com.footballpredictor.repository;

import com.footballpredictor.entity.Season;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SeasonRepository extends JpaRepository<Season, Long> {
    Optional<Season> findFirstByActiveTrueOrderByStartDateDesc();
    Optional<Season> findByName(String name);
}
