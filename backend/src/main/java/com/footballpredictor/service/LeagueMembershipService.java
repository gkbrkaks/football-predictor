package com.footballpredictor.service;

import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.LeagueMemberRepository;
import com.footballpredictor.repository.LeagueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LeagueMembershipService {

    private final LeagueMemberRepository leagueMemberRepository;
    private final LeagueRepository leagueRepository;

    @Transactional(readOnly = true)
    public void assertCanCreatePrivateLeague(User user) {
        if (leagueMemberRepository.existsByUserAndLeague_LeagueType(user, LeagueType.PRIVATE)) {
            throw new ApiException("Zaten bir özel ligdesin", HttpStatus.CONFLICT);
        }
        if (leagueRepository.existsByOwnerAndLeagueType(user, LeagueType.PRIVATE)) {
            throw new ApiException("Zaten bir özel lig oluşturdun", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public void assertCanJoinPrivateLeague(User user) {
        if (leagueMemberRepository.existsByUserAndLeague_LeagueType(user, LeagueType.PRIVATE)) {
            throw new ApiException("Zaten bir özel ligdesin", HttpStatus.CONFLICT);
        }
        if (leagueRepository.existsByOwnerAndLeagueType(user, LeagueType.PRIVATE)) {
            throw new ApiException("Özel lig oluşturduğun için başka özel lige katılamazsın", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public void assertCanCreatePublicLeague(User user) {
        if (leagueMemberRepository.existsByUserAndLeague_LeagueType(user, LeagueType.PUBLIC)) {
            throw new ApiException("Zaten bir açık ligdesin", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public void assertCanJoinPublicLeague(User user) {
        if (leagueMemberRepository.existsByUserAndLeague_LeagueType(user, LeagueType.PUBLIC)) {
            throw new ApiException("Zaten bir açık ligdesin", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public Optional<League> getPrivateLeague(User user) {
        return leagueMemberRepository.findFirstByUserAndLeague_LeagueType(user, LeagueType.PRIVATE)
                .map(m -> m.getLeague())
                .or(() -> leagueRepository.findFirstByOwnerAndLeagueType(user, LeagueType.PRIVATE));
    }

    @Transactional(readOnly = true)
    public Optional<League> getPublicLeague(User user) {
        return leagueMemberRepository.findFirstByUserAndLeague_LeagueType(user, LeagueType.PUBLIC)
                .map(m -> m.getLeague());
    }
}
