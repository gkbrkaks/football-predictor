package com.footballpredictor.service;

import com.footballpredictor.dto.request.CreateLeagueRequest;
import com.footballpredictor.dto.request.JoinLeagueRequest;
import com.footballpredictor.dto.request.LoginRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.LeagueResponse;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueMemberRole;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.LeagueMemberRepository;
import com.footballpredictor.repository.LeagueRepository;
import com.footballpredictor.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class AccountDeletionIntegrationTest {

    @Autowired AccountDeletionService deletion;
    @Autowired AuthService authService;
    @Autowired LeagueService leagueService;
    @Autowired UserRepository userRepository;
    @Autowired LeagueRepository leagueRepository;
    @Autowired LeagueMemberRepository leagueMemberRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void disclaimerAcceptanceIsStored() {
        User u = register("disc");
        assertThat(u.getAgeConfirmedAt()).isNotNull();
        assertThat(u.getDisclaimerAcceptedAt()).isNull();
        deletion.acceptDisclaimer(u);
        assertThat(userRepository.findById(u.getId()).orElseThrow().getDisclaimerAcceptedAt()).isNotNull();
    }

    @Test
    void wrongPasswordIsRejected() {
        User u = register("wp");
        assertThatThrownBy(() -> deletion.deleteAccount(u, "nope"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("WRONG_PASSWORD");
    }

    @Test
    void deletesPersonalDataAnonymisesAndTransfersLeagues() {
        User owner = register("own");
        User friend = register("fr");
        LeagueResponse shared = leagueService.createLeague(owner, league("Ofis", LeagueType.PRIVATE));
        LeagueResponse alone = leagueService.createLeague(owner, league("Tek", LeagueType.PUBLIC));
        JoinLeagueRequest join = new JoinLeagueRequest();
        join.setInviteCode(leagueService.getLeague(shared.getId(), owner).getInviteCode());
        leagueService.joinPrivateLeague(friend, join);
        String email = owner.getEmail();

        deletion.deleteAccount(owner, "secret123");

        User gone = userRepository.findById(owner.getId()).orElseThrow();
        assertThat(gone.getDeletedAt()).isNotNull();
        assertThat(gone.getUsername()).startsWith("Silinmiş kullanıcı");
        assertThat(gone.getEmail()).doesNotContain(email);
        assertThat(userRepository.findByEmail(email)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_wallets WHERE user_id = ?", Long.class, owner.getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM league_members WHERE user_id = ?", Long.class, owner.getId())).isZero();

        // shared league now belongs to the friend, the empty one is closed
        League sharedLeague = leagueRepository.findById(shared.getId()).orElseThrow();
        assertThat(sharedLeague.getOwner().getId()).isEqualTo(friend.getId());
        assertThat(sharedLeague.isActive()).isTrue();
        assertThat(leagueMemberRepository.findByLeagueAndUser(sharedLeague, friend).orElseThrow().getRole())
                .isEqualTo(LeagueMemberRole.OWNER);
        assertThat(leagueRepository.findById(alone.getId()).orElseThrow().isActive()).isFalse();

        // the email is free again and the old password no longer logs in
        LoginRequest login = new LoginRequest();
        login.setEmail(email);
        login.setPassword("secret123");
        assertThatThrownBy(() -> authService.login(login)).isInstanceOf(RuntimeException.class);
    }

    private User register(String name) {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(name + suffix);
        req.setEmail(name + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail(name + suffix + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest league(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
