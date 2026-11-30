package com.footballpredictor.service;

import com.footballpredictor.dto.request.CreateLeagueRequest;
import com.footballpredictor.dto.request.JoinLeagueRequest;
import com.footballpredictor.dto.request.LeagueInvitationBatchRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.LeagueResponse;
import com.footballpredictor.entity.FriendLink;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.FriendLinkRepository;
import com.footballpredictor.repository.LeagueMemberRepository;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class LeagueMemberLimitIntegrationTest {

    @Autowired AuthService authService;
    @Autowired LeagueService leagueService;
    @Autowired LeagueInvitationService invitationService;
    @Autowired UserRepository userRepository;
    @Autowired LeagueRepository leagueRepository;
    @Autowired LeagueMemberRepository memberRepository;
    @Autowired FriendLinkRepository friendLinkRepository;

    @Test
    void privateLeagueTakesAtMost20PlayersAndRefusesInvitationsWhenFull() {
        User owner = register("own");
        LeagueResponse league = leagueService.createLeague(owner, request("Ofis", LeagueType.PRIVATE));
        assertThat(league.getMaxMembers()).isEqualTo(League.MAX_MEMBERS).isEqualTo(20);
        String code = leagueService.getLeague(league.getId(), owner).getInviteCode();

        for (int i = 0; i < 19; i++) {
            JoinLeagueRequest join = new JoinLeagueRequest();
            join.setInviteCode(code);
            leagueService.joinPrivateLeague(register("p" + i), join);
        }
        League saved = leagueRepository.findById(league.getId()).orElseThrow();
        assertThat(memberRepository.countByLeague(saved)).isEqualTo(20);

        JoinLeagueRequest late = new JoinLeagueRequest();
        late.setInviteCode(code);
        assertThatThrownBy(() -> leagueService.joinPrivateLeague(register("late"), late))
                .isInstanceOf(ApiException.class).hasMessageContaining("Lig dolu");

        User friend = register("fr");
        long[] pair = FriendLink.canonicalPair(owner.getId(), friend.getId());
        friendLinkRepository.save(FriendLink.builder().userLowId(pair[0]).userHighId(pair[1]).build());
        LeagueInvitationBatchRequest invite = new LeagueInvitationBatchRequest();
        invite.setInvitedUserIds(List.of(friend.getId()));
        assertThatThrownBy(() -> invitationService.sendInvitations(owner, league.getId(), invite))
                .isInstanceOf(ApiException.class).hasMessageContaining("Lig dolu");
    }

    @Test
    void publicLeagueIsAlsoLimitedTo20() {
        User owner = register("pub");
        LeagueResponse league = leagueService.createLeague(owner, request("Açık", LeagueType.PUBLIC));
        assertThat(league.getMaxMembers()).isEqualTo(20);
        for (int i = 0; i < 19; i++) {
            leagueService.joinPublicLeague(register("q" + i), league.getId());
        }
        assertThatThrownBy(() -> leagueService.joinPublicLeague(register("late"), league.getId()))
                .isInstanceOf(ApiException.class).hasMessageContaining("Lig dolu");
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest request(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
