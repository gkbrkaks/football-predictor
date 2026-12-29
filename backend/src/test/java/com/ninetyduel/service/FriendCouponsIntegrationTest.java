package com.ninetyduel.service;

import com.ninetyduel.dto.request.*;
import com.ninetyduel.dto.response.CouponResponse;
import com.ninetyduel.dto.response.FriendProfileResponse;
import com.ninetyduel.dto.response.PublicStatsResponse;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.dto.response.OddsMarketGroupResponse;
import com.ninetyduel.dto.response.OddsOptionResponse;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.PredictionPick;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.*;
import com.ninetyduel.service.odds.MatchOddsStore;
import com.ninetyduel.service.premium.StorePlatform;
import com.ninetyduel.service.premium.SubscriptionStatus;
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
    @Autowired BlockService blockService;
    @Autowired FollowService followService;
    @Autowired FriendService friendService;
    @Autowired ProfileStatsService profileStatsService;
    @Autowired GamificationService gamificationService;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserFollowRepository userFollowRepository;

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
    void anyPremiumPlayerSeesGlobalCouponsOfStrangersAndHidingNoLongerApplies() {
        User ali = register("ali");
        User ayse = register("ayse");
        User stranger = register("str");

        assertThatThrownBy(() -> couponService.getFriendCoupons(ali, ayse.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("PREMIUM_REQUIRED");
        premium(ali);
        assertThat(couponService.getFriendCoupons(ali, stranger.getId())).isEmpty();

        Match m = matchWithOdds();
        CouponResponse c = couponService.submitGlobal(stranger, coupon(m, "home"));
        profileService.updateShareCoupons(stranger, false); // old setting: ignored now
        assertThat(couponService.getFriendCoupons(ali, stranger.getId())).extracting(CouponResponse::getId)
                .containsExactly(c.getId());
        assertThat(profileService.getMyProfile(stranger).isShareCoupons()).isTrue();

        blockService.blockUser(stranger, ali.getId());
        assertThatThrownBy(() -> couponService.getFriendCoupons(ali, stranger.getId()))
                .extracting(e -> ((ApiException) e).getStatus().value()).isEqualTo(404);
    }

    @Test
    void premiumFollowsUpToFivePlayers() {
        User ali = register("ali");
        User target = register("t");
        assertThatThrownBy(() -> followService.follow(ali, target.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("PREMIUM_REQUIRED");
        premium(ali);
        for (int i = 0; i < FollowService.MAX_FOLLOWS; i++) {
            followService.follow(ali, register("f" + i).getId());
        }
        assertThat(followService.list(ali)).hasSize(FollowService.MAX_FOLLOWS);
        assertThatThrownBy(() -> followService.follow(ali, target.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(FollowService.FOLLOW_LIMIT);
        Long first = followService.list(ali).get(0).getUserId();
        followService.unfollow(ali, first);
        assertThat(followService.follow(ali, target.getId())).extracting(r -> r.getUserId()).contains(target.getId());
        assertThat(followService.followerCount(target.getId())).isEqualTo(1);
        assertThatThrownBy(() -> followService.follow(ali, ali.getId())).isInstanceOf(ApiException.class);

        blockService.blockUser(target, ali.getId());
        assertThat(followService.isFollowing(ali, target.getId())).isFalse();
    }

    @Test
    void followersGetOnePushPerBurstOnlyForCouponsTheyCanSee() {
        User ali = register("ali");
        User ayse = register("ayse");
        premium(ali);
        followService.follow(ali, ayse.getId());
        Match m = matchWithOdds();

        CouponResponse first = couponService.submitGlobal(ayse, coupon(m, "home"));
        assertThat(followService.notifyFollowers(first.getId())).isEqualTo(1);
        assertThat(notificationRepository.findAll()).anyMatch(n -> n.getUser().getId().equals(ali.getId())
                && n.getType() == com.ninetyduel.enums.NotificationType.FOLLOWED_COUPON
                && n.getTitle().equals(ayse.getUsername() + " yeni bir kupon yaptı"));

        CouponResponse second = couponService.submitGlobal(ayse, coupon(m, "away"));
        assertThat(followService.notifyFollowers(second.getId())).isZero(); // same burst

        userFollowRepository.findAll().forEach(f -> { f.setLastNotifiedAt(null); userFollowRepository.save(f); });
        LeagueResponse own = leagueService.createLeague(ayse, league("Ayşe", LeagueType.PUBLIC));
        CouponResponse hidden = couponService.submitPublic(ayse, own.getId(), coupon(m, "home"));
        assertThat(followService.notifyFollowers(hidden.getId())).isZero(); // ali is not in that league

        subscriptionRepository.deleteAll(subscriptionRepository.findByUserOrderByExpiresAtDesc(ali));
        assertThat(followService.notifyFollowers(couponService.submitGlobal(ayse, coupon(m, "away")).getId()))
                .isZero(); // premium ended: follow kept, pushes paused
        assertThat(followService.isFollowing(ali, ayse.getId())).isTrue();
    }

    @Test
    void publicStatsCountLast30DaysAndAllTime() {
        User ali = register("ali");
        User ayse = register("ayse");
        Match m = matchWithOdds();
        couponService.submitGlobal(ayse, coupon(m, "home"));
        couponService.submitGlobal(ayse, coupon(m, "away"));
        couponService.submitGlobal(ayse, coupon(m, "home"));
        gamificationService.recordCouponResult(ayse, true, new BigDecimal("3.456"));
        gamificationService.recordCouponResult(ayse, true, new BigDecimal("1.50"));
        gamificationService.recordCouponResult(ayse, false, null);
        gamificationService.recordSelectionResult(ayse, com.ninetyduel.enums.SettlementResult.WON);
        gamificationService.recordSelectionResult(ayse, com.ninetyduel.enums.SettlementResult.VOID);

        PublicStatsResponse stats = profileStatsService.stats(ayse.getId());
        assertThat(stats.getLast30Days().getCoupons()).isEqualTo(3);
        assertThat(stats.getLast30Days().getPending()).isEqualTo(3);
        assertThat(stats.getLast30Days().getCouponWinRate()).isNull();
        assertThat(stats.getAllTime().getCoupons()).isEqualTo(3);
        assertThat(stats.getAllTime().getWon()).isEqualTo(2);
        assertThat(stats.getAllTime().getLost()).isEqualTo(1);
        assertThat(stats.getAllTime().getCouponWinRate()).isEqualTo(66.7);
        assertThat(stats.getAllTime().getPickAccuracy()).isEqualTo(100.0);
        assertThat(stats.getAllTime().getAvgWonOdds()).isEqualByComparingTo("2.48");

        FriendProfileResponse profile = friendService.getFriendProfile(ali, ayse.getId());
        assertThat(profile.getStats().getAllTime().getCoupons()).isEqualTo(3);
        assertThat(profile.isFollowing()).isFalse();
        assertThat(profile.isCouponsShared()).isTrue();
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
