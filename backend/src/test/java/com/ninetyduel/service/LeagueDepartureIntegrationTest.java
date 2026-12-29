package com.ninetyduel.service;

import com.ninetyduel.dto.request.CreateLeagueRequest;
import com.ninetyduel.dto.request.JoinLeagueRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.response.LeaderboardEntryResponse;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.entity.Subscription;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.PeriodType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.SubscriptionRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.premium.AppleStoreClient;
import com.ninetyduel.service.premium.GoogleStoreClient;
import com.ninetyduel.service.premium.LeagueAccessService;
import com.ninetyduel.service.premium.PremiumService;
import com.ninetyduel.service.premium.StorePlatform;
import com.ninetyduel.service.premium.SubscriptionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class LeagueDepartureIntegrationTest {

    @MockBean AppleStoreClient appleClient;
    @MockBean GoogleStoreClient googleClient;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired LeagueService leagueService;
    @Autowired LeagueDepartureService departures;
    @Autowired LeagueAccessService access;
    @Autowired LeaderboardService leaderboardService;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.ninetyduel.repository.ActiveLeagueChangeRepository changeRepository;

    private User owner;
    private User otherOwner;
    private User player;

    @BeforeEach
    void setUp() {
        owner = register("ow");
        otherOwner = register("oo");
        player = register("pl");
    }

    @Test
    void freePlayerLeavesThenWaitsSevenDaysForANewLeagueButCanRejoin() {
        LeagueResponse office = leagueService.createLeague(owner, league("Ofis"));
        LeagueResponse family = leagueService.createLeague(otherOwner, league("Aile"));
        join(player, office);
        assertThat(rankedUserIds(office.getId())).contains(player.getId());
        LeagueResponse seen = leagueService.getLeague(office.getId(), player);
        assertThat(seen.isCanLeave()).isTrue();
        assertThat(seen.getLeaveCooldownDays()).isEqualTo(7);

        departures.leave(player, office.getId());
        assertThat(rankedUserIds(office.getId())).doesNotContain(player.getId());

        // another league: blocked for 7 days, offered as premium
        assertThatThrownBy(() -> join(player, family))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);
        assertThatThrownBy(() -> leagueService.createLeague(player, league("Yeni")))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);

        // the league they left: back at once, ranked again
        join(player, office);
        assertThat(rankedUserIds(office.getId())).contains(player.getId());

        // a week later a new league works (after leaving the first one again)
        departures.leave(player, office.getId());
        jdbc.update("update league_departures set created_at = ?",
                Timestamp.from(Instant.now().minus(8, ChronoUnit.DAYS)));
        join(player, family);
    }

    @Test
    void premiumPlayerHasNoCooldown() {
        LeagueResponse office = leagueService.createLeague(owner, league("Ofis"));
        LeagueResponse family = leagueService.createLeague(otherOwner, league("Aile"));
        makePremium(player);
        join(player, office);
        assertThat(leagueService.getLeague(office.getId(), player).getLeaveCooldownDays()).isNull();
        departures.leave(player, office.getId());
        join(player, family);
    }

    @Test
    void ownerRemovesAMemberWhoCannotComeBackButIsNotPenalised() {
        LeagueResponse office = leagueService.createLeague(owner, league("Ofis"));
        LeagueResponse family = leagueService.createLeague(otherOwner, league("Aile"));
        join(player, office);

        assertThatThrownBy(() -> departures.removeMember(player, office.getId(), owner.getId()))
                .isInstanceOf(ApiException.class); // only the owner may remove
        assertThatThrownBy(() -> departures.leave(owner, office.getId()))
                .isInstanceOf(ApiException.class); // the owner cannot leave

        departures.removeMember(owner, office.getId(), player.getId());
        assertThat(leagueService.getLeague(office.getId(), owner).getMemberCount()).isEqualTo(1);
        assertThat(rankedUserIds(office.getId())).doesNotContain(player.getId());

        assertThatThrownBy(() -> join(player, office)).isInstanceOf(ApiException.class);
        join(player, family); // no cooldown after being removed
    }

    @Test
    void lapsedPremiumUserLeavingTheActiveLeagueGetsNoFreeSwitch() {
        LeagueResponse first = leagueService.createLeague(owner, league("Ofis"));
        LeagueResponse second = leagueService.createLeague(otherOwner, league("Aile"));
        Subscription sub = makePremium(player);
        join(player, first);
        join(player, second);
        sub.setStatus(SubscriptionStatus.EXPIRED);
        sub.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        subscriptionRepository.save(sub);

        assertThat(access.activeLeagueIds(player, LeagueType.PRIVATE)).containsExactly(first.getId());
        assertThat(leagueService.getLeague(first.getId(), player).isLeaveVacatesActive()).isTrue();
        assertThat(leagueService.getLeague(second.getId(), player).isLeaveVacatesActive()).isFalse();

        departures.leave(player, first.getId());

        // the other league does not become active right away
        assertThat(access.activeLeagueIds(player, LeagueType.PRIVATE)).isEmpty();
        assertThat(leagueService.getLeague(second.getId(), player).isReadOnly()).isTrue();

        // after the 30-day change cooldown it opens again
        var change = changeRepository.findByUserAndLeagueType(player, LeagueType.PRIVATE).orElseThrow();
        change.setChangedAt(Instant.now().minus(31, ChronoUnit.DAYS));
        changeRepository.save(change);
        assertThat(access.activeLeagueIds(player, LeagueType.PRIVATE)).containsExactly(second.getId());
    }

    private java.util.List<Long> rankedUserIds(Long leagueId) {
        return leaderboardService.getLeaderboard(leagueId, PeriodType.ALL_TIME, null).stream()
                .map(LeaderboardEntryResponse::getUserId).toList();
    }

    private void join(User user, LeagueResponse league) {
        JoinLeagueRequest req = new JoinLeagueRequest();
        req.setInviteCode(leagueService.getLeague(league.getId(), league.getOwnerId().equals(owner.getId()) ? owner : otherOwner)
                .getInviteCode());
        leagueService.joinPrivateLeague(user, req);
    }

    private Subscription makePremium(User user) {
        return subscriptionRepository.save(Subscription.builder()
                .user(user).platform(StorePlatform.APPLE).storeId("orig-" + UUID.randomUUID()).productId("premium.monthly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true)
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS)).lastVerifiedAt(Instant.now())
                .build());
    }

    private User register(String prefix) {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(prefix + suffix);
        req.setEmail(prefix + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail(prefix + suffix + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest league(String name) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(LeagueType.PRIVATE);
        return r;
    }
}
