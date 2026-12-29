package com.ninetyduel.service;

import com.ninetyduel.entity.League;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.LeagueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LeagueMembershipService {

    private final LeagueMemberRepository leagueMemberRepository;
    private final LeagueRepository leagueRepository;
    private final com.ninetyduel.service.premium.PremiumService premiumService;

    /** Free: 1 private league (created or joined). Premium: premium.premium-limits. */
    @Transactional(readOnly = true)
    public void assertCanCreatePrivateLeague(User user) {
        premiumService.assertCanAddLeague(user, LeagueType.PRIVATE);
    }

    @Transactional(readOnly = true)
    public void assertCanJoinPrivateLeague(User user) {
        premiumService.assertCanAddLeague(user, LeagueType.PRIVATE);
    }

    /** Free: 1 public league (created or joined). Premium: premium.premium-limits, at most 3 owned. */
    @Transactional(readOnly = true)
    public void assertCanCreatePublicLeague(User user) {
        premiumService.assertCanAddLeague(user, LeagueType.PUBLIC);
        premiumService.assertCanCreatePublicLeague(user);
    }

    @Transactional(readOnly = true)
    public void assertCanJoinPublicLeague(User user) {
        premiumService.assertCanAddLeague(user, LeagueType.PUBLIC);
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
