package com.footballpredictor.service;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.Season;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.SeasonRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
public class GlobalLeagueService implements ApplicationRunner {

    private final LeagueRepository leagueRepository;
    private final SeasonRepository seasonRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureGlobalLeague();
    }

    @Transactional(readOnly = true)
    public League getGlobalLeague() {
        return leagueRepository.findFirstByLeagueTypeAndActiveTrue(LeagueType.GLOBAL)
                .or(() -> leagueRepository.findFirstByActiveTrueOrderByIdAsc())
                .orElseThrow(() -> new ApiException(
                        "Global lig bulunamadı", HttpStatus.INTERNAL_SERVER_ERROR));
    }

    @Transactional(readOnly = true)
    public League resolveLeague(Long leagueId) {
        if (leagueId != null) {
            return leagueRepository.findById(leagueId)
                    .orElseThrow(() -> new ApiException("Lig bulunamadı", HttpStatus.NOT_FOUND));
        }
        return getGlobalLeague();
    }

    @Transactional
    public League ensureGlobalLeague() {
        return leagueRepository.findFirstByLeagueTypeAndActiveTrue(LeagueType.GLOBAL)
                .orElseGet(() -> {
                    log.info("Global lig bulunamadı, varsayılan lig oluşturuluyor");
                    Season season = seasonRepository.findFirstByActiveTrueOrderByStartDateDesc()
                            .orElseGet(this::createDefaultSeason);

                    return leagueRepository.save(League.builder()
                            .name("Global League")
                            .season(season.getName())
                            .seasonRef(season)
                            .leagueType(LeagueType.GLOBAL)
                            .active(true)
                            .maxMembers(999_999)
                            .build());
                });
    }

    private Season createDefaultSeason() {
        return seasonRepository.save(Season.builder()
                .name("2025/26")
                .startDate(LocalDate.of(2025, 8, 1))
                .endDate(LocalDate.of(2026, 5, 31))
                .active(true)
                .build());
    }
}
