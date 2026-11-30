package com.footballpredictor.service;

import com.footballpredictor.dto.request.*;
import com.footballpredictor.dto.response.CouponResponse;
import com.footballpredictor.dto.response.LeagueResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.*;
import com.footballpredictor.service.odds.MatchOddsStore;
import com.footballpredictor.service.premium.StorePlatform;
import com.footballpredictor.service.premium.SubscriptionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class FriendCouponsIntegrationTest {

    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired CouponService couponService;
    @Autowired LeagueService leagueService;
    @Autowired ProfileService profileService;
    @Autowired MatchRepository matchRepository;
    @Autowired MatchOddsStore matchOddsStore;
    @Autowired FriendLinkRepository friendLinkRepository;
    @Autowired SubscriptionRepository subscriptionRepository;

    @Test
    void premiumFriendSeesGlobalAndSharedLeagueCouponsIncludingOpenPicks() {
        User ali = register("ali");
        User ayse = register("ayse");
        befriend(ali, ayse);
        premium(ali);

        LeagueResponse shared = leagueService.createLeague(ali, league("Ortak", LeagueType.PRIVATE));
        JoinLeagueRequest join = new JoinLeagueRequest();
        join.setInviteCode(leagueService.getLeague(shared.getId(), ali).getInviteCode());
        leagueService.joinPrivateLeague(ayse, join);
        LeagueResponse own = leagueService.createLeague(ayse, league("Sadece Ayşe", LeagueType.PUBLIC));

        Match m = matchWithOdds();
        CouponResponse global = couponService.submitGlobal(ayse, coupon(m, "home"));
        CouponResponse inShared = couponService.submitPrivate(ayse, shared.getId(), coupon(m, "away"));
        CouponResponse notShared = couponService.submitPublic(ayse, own.getId(), coupon(m, "home"));

        List<CouponResponse> seen = couponService.getFriendCoupons(ali, ayse.getId());
        assertThat(seen).extracting(CouponResponse::getId)
                .contains(global.getId(), inShared.getId())
                .doesNotContain(notShared.getId());
        // open coupon: the pick is visible
        assertThat(seen.stream().filter(c -> c.getId().equals(global.getId())).findFirst().orElseThrow()
                .getSelections().get(0).getSelectionKey()).isEqualTo("Bet365|ML||home");
    }

    @Test
    void refusedForFreeUsersStrangersAndHiddenCoupons() {
        User ali = register("ali");
        User ayse = register("ayse");
        User stranger = register("str");
        befriend(ali, ayse);

        assertThatThrownBy(() -> couponService.getFriendCoupons(ali, ayse.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("PREMIUM_REQUIRED");
        premium(ali);
        assertThatThrownBy(() -> couponService.getFriendCoupons(ali, stranger.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("NOT_FRIENDS");

        profileService.updateShareCoupons(ayse, false);
        assertThatThrownBy(() -> couponService.getFriendCoupons(ali, ayse.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("COUPONS_HIDDEN");
        profileService.updateShareCoupons(ayse, true);
        assertThat(couponService.getFriendCoupons(ali, ayse.getId())).isEmpty();
    }

    private Match matchWithOdds() {
        Match match = matchRepository.save(Match.builder()
                .externalId("fc-" + UUID.randomUUID()).homeTeam("Home").awayTeam("Away")
                .kickoffAt(Instant.now().plus(1, ChronoUnit.DAYS)).status(MatchStatus.SCHEDULED).build());
        matchOddsStore.persist(match, List.of(OddsMarketGroupResponse.builder().marketName("ML")
                .options(List.of(option("home", PredictionPick.H), option("away", PredictionPick.A))).build()));
        return match;
    }

    private static OddsOptionResponse option(String outcome, PredictionPick pick) {
        return OddsOptionResponse.builder().key("Bet365|ML||" + outcome).bookmaker("Bet365").marketName("ML")
                .outcome(outcome).label(outcome + " @ 2.00").odds(new BigDecimal("2.00")).pick(pick).build();
    }

    private static CouponSubmitRequest coupon(Match match, String outcome) {
        CouponSelectionRequest s = new CouponSelectionRequest();
        s.setMatchId(match.getId());
        s.setSelectionKey("Bet365|ML||" + outcome);
        s.setOdds(new BigDecimal("2.00"));
        CouponSubmitRequest r = new CouponSubmitRequest();
        r.setStakeAmount(100);
        r.setSelections(List.of(s));
        return r;
    }

    private void befriend(User a, User b) {
        long[] pair = FriendLink.canonicalPair(a.getId(), b.getId());
        friendLinkRepository.save(FriendLink.builder().userLowId(pair[0]).userHighId(pair[1]).build());
    }

    private void premium(User u) {
        subscriptionRepository.save(Subscription.builder().user(u).platform(StorePlatform.APPLE)
                .storeId("fc-" + u.getId()).productId("premium.monthly").status(SubscriptionStatus.ACTIVE)
                .autoRenew(true).expiresAt(Instant.now().plus(30, ChronoUnit.DAYS)).lastVerifiedAt(Instant.now()).build());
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

    private static CreateLeagueRequest league(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
