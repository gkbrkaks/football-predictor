package com.footballpredictor.service.premium;

import com.footballpredictor.dto.request.CouponSubmitRequest;
import com.footballpredictor.dto.request.CreateLeagueRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.LeagueResponse;
import com.footballpredictor.entity.Subscription;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.ActiveLeagueChangeRepository;
import com.footballpredictor.repository.SubscriptionRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.service.AuthService;
import com.footballpredictor.service.CouponService;
import com.footballpredictor.service.LeagueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class ReadOnlyLeaguesIntegrationTest {

    @MockBean AppleStoreClient appleClient;
    @MockBean GoogleStoreClient googleClient;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired ActiveLeagueChangeRepository changeRepository;
    @Autowired LeagueService leagueService;
    @Autowired LeagueAccessService access;
    @Autowired CouponService couponService;

    private User user;
    private Subscription subscription;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("ro" + suffix);
        req.setEmail("ro" + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        user = userRepository.findByEmail("ro" + suffix + "@test.dev").orElseThrow();
        subscription = subscriptionRepository.save(Subscription.builder()
                .user(user).platform(StorePlatform.APPLE).storeId("orig-" + suffix).productId("premium.monthly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true)
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS)).lastVerifiedAt(Instant.now())
                .build());
    }

    @Test
    void leaguesAboveFreeLimitBecomeReadOnlyWhenPremiumEnds() {
        LeagueResponse oldest = leagueService.createLeague(user, league("Ofis"));
        LeagueResponse second = leagueService.createLeague(user, league("Aile"));
        LeagueResponse third = leagueService.createLeague(user, league("Okul"));
        assertThat(access.activeLeagueIds(user, LeagueType.PRIVATE)).hasSize(3); // premium: all active

        expirePremium();

        assertThat(access.activeLeagueIds(user, LeagueType.PRIVATE)).containsExactly(oldest.getId());
        assertThat(leagueService.getLeague(second.getId(), user).isReadOnly()).isTrue();
        assertThat(leagueService.getLeague(oldest.getId(), user).isReadOnly()).isFalse();
        assertThat(access.readOnlyCount(user, LeagueType.PRIVATE)).isEqualTo(2);

        // no new coupons in a read-only league, still fine in the active one (fails later on validation)
        assertThatThrownBy(() -> couponService.submitPrivate(user, second.getId(), emptyCoupon()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(LeagueAccessService.LEAGUE_READ_ONLY);
        assertThatThrownBy(() -> couponService.submitPrivate(user, oldest.getId(), emptyCoupon()))
                .extracting(e -> ((ApiException) e).getCode()).isNull();

        // can't add a fourth league
        assertThatThrownBy(() -> leagueService.createLeague(user, league("Yeni")))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);
    }

    @Test
    void userCanSwitchActiveLeagueOncePerWeek() {
        LeagueResponse oldest = leagueService.createLeague(user, league("Ofis"));
        LeagueResponse second = leagueService.createLeague(user, league("Aile"));
        LeagueResponse third = leagueService.createLeague(user, league("Okul"));
        expirePremium();

        leagueService.activateLeague(user, third.getId());
        assertThat(access.activeLeagueIds(user, LeagueType.PRIVATE)).containsExactly(third.getId());
        assertThat(leagueService.getLeague(oldest.getId(), user).isReadOnly()).isTrue();
        assertThat(access.activeChangeAvailableAt(user, LeagueType.PRIVATE)).isAfter(Instant.now().plus(6, ChronoUnit.DAYS));

        assertThatThrownBy(() -> leagueService.activateLeague(user, second.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(LeagueAccessService.ACTIVE_CHANGE_COOLDOWN);

        // a week later it works again
        var change = changeRepository.findByUserAndLeagueType(user, LeagueType.PRIVATE).orElseThrow();
        change.setChangedAt(Instant.now().minus(8, ChronoUnit.DAYS));
        changeRepository.save(change);
        leagueService.activateLeague(user, second.getId());
        assertThat(access.activeLeagueIds(user, LeagueType.PRIVATE)).containsExactly(second.getId());
    }

    @Test
    void renewingPremiumReopensEveryLeague() {
        leagueService.createLeague(user, league("Ofis"));
        LeagueResponse second = leagueService.createLeague(user, league("Aile"));
        expirePremium();
        assertThat(leagueService.getLeague(second.getId(), user).isReadOnly()).isTrue();

        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        subscriptionRepository.save(subscription);

        assertThat(leagueService.getLeague(second.getId(), user).isReadOnly()).isFalse();
        assertThat(access.readOnlyCount(user, LeagueType.PRIVATE)).isZero();
    }

    @Test
    void ownersPremiumEndingNeverAffectsOtherMembers() {
        leagueService.createLeague(user, league("Ofis"));
        LeagueResponse family = leagueService.createLeague(user, league("Aile"));

        // a free friend joins the owner's second league (it is the friend's only private league)
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("fr" + suffix);
        req.setEmail("fr" + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        User friend = userRepository.findByEmail("fr" + suffix + "@test.dev").orElseThrow();
        var join = new com.footballpredictor.dto.request.JoinLeagueRequest();
        join.setInviteCode(leagueService.getLeague(family.getId(), user).getInviteCode());
        leagueService.joinPrivateLeague(friend, join);

        expirePremium();

        // read-only for the owner only; the league itself stays open for everyone else
        assertThat(leagueService.getLeague(family.getId(), user).isReadOnly()).isTrue();
        assertThat(leagueService.getLeague(family.getId(), friend).isReadOnly()).isFalse();
        assertThat(leagueService.getLeague(family.getId(), friend).getMemberCount()).isEqualTo(2);
        assertThatThrownBy(() -> couponService.submitPrivate(friend, family.getId(), emptyCoupon()))
                .extracting(e -> ((ApiException) e).getCode()).isNull(); // only fails on empty selections
    }

    private void expirePremium() {
        subscription.setStatus(SubscriptionStatus.EXPIRED);
        subscription.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        subscriptionRepository.save(subscription);
    }

    private static CreateLeagueRequest league(String name) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(LeagueType.PRIVATE);
        return r;
    }

    private static CouponSubmitRequest emptyCoupon() {
        CouponSubmitRequest r = new CouponSubmitRequest();
        r.setStakeAmount(100);
        r.setSelections(List.of());
        return r;
    }
}
