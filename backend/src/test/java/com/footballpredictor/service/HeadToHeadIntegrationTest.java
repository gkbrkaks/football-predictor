package com.footballpredictor.service;

import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.HeadToHeadResponse;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.*;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.*;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class HeadToHeadIntegrationTest {

    @Autowired HeadToHeadService headToHead;
    @Autowired FriendService friendService;
    @Autowired LeaderboardService leaderboardService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired FriendLinkRepository friendLinkRepository;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired MatchRepository matchRepository;
    @Autowired CouponRepository couponRepository;

    @Test
    void comparesSettledPicksOnCommonMatches() {
        User me = register("me");
        User friend = register("fr");
        befriend(me, friend);
        premium(me);

        Match m1 = finished(1), m2 = finished(2), m3 = finished(3), onlyMine = finished(4);
        coupon(me, pick(m1, SettlementResult.WON, "2.10"), pick(m2, SettlementResult.LOST, "1.80"),
                pick(m3, SettlementResult.WON, "1.50"), pick(onlyMine, SettlementResult.WON, "3.40"));
        coupon(friend, pick(m1, SettlementResult.LOST, "1.70"), pick(m2, SettlementResult.WON, "2.00"),
                pick(m3, SettlementResult.VOID, "1.90"));

        HeadToHeadResponse r = headToHead.compare(me, friend.getId());

        assertThat(r.getCommonMatches()).isEqualTo(2); // m3 is void for the friend
        assertThat(r.getMeAhead()).isEqualTo(1);
        assertThat(r.getFriendAhead()).isEqualTo(1);
        assertThat(r.getMe().getSettledPicks()).isEqualTo(4);
        assertThat(r.getMe().getWonPicks()).isEqualTo(3);
        assertThat(r.getMe().getHitRate()).isEqualTo(75.0);
        assertThat(r.getMe().getBestWinningOdds()).isEqualTo(3.40);
        assertThat(r.getMe().isPremium()).isTrue();
        assertThat(r.getFriend().getSettledPicks()).isEqualTo(2);
        assertThat(r.getFriend().isPremium()).isFalse();
        assertThat(r.getRecent()).hasSize(2);
    }

    @Test
    void requiresPremiumAndFriendship() {
        User me = register("np");
        User other = register("ot");
        assertThatThrownBy(() -> headToHead.compare(me, other.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("PREMIUM_REQUIRED");
        premium(me);
        assertThatThrownBy(() -> headToHead.compare(me, other.getId()))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("NOT_FRIENDS");
    }

    @Test
    void premiumBadgeShowsInFriendListAndLeaderboard() {
        User me = register("bm");
        User friend = register("bf");
        befriend(me, friend);
        premium(friend);
        assertThat(friendService.getFriends(me, null)).singleElement()
                .satisfies(f -> assertThat(f.isPremium()).isTrue());
        assertThat(leaderboardService.getLeaderboard()).filteredOn(e -> e.getUserId().equals(friend.getId()))
                .singleElement().satisfies(e -> assertThat(e.isPremium()).isTrue());
        assertThat(leaderboardService.getLeaderboard()).filteredOn(e -> e.getUserId().equals(me.getId()))
                .singleElement().satisfies(e -> assertThat(e.isPremium()).isFalse());
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(name + s);
        req.setEmail(name + s + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }

    private void befriend(User a, User b) {
        long[] pair = FriendLink.canonicalPair(a.getId(), b.getId());
        friendLinkRepository.save(FriendLink.builder().userLowId(pair[0]).userHighId(pair[1]).build());
    }

    private void premium(User u) {
        subscriptionRepository.save(Subscription.builder()
                .user(u).platform(StorePlatform.APPLE).storeId("h2h-" + u.getId()).productId("premium.monthly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true)
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS)).lastVerifiedAt(Instant.now())
                .build());
    }

    private Match finished(int daysAgo) {
        return matchRepository.save(Match.builder()
                .externalId("h2h-" + UUID.randomUUID()).homeTeam("Home" + daysAgo).awayTeam("Away")
                .kickoffAt(Instant.now().minus(daysAgo, ChronoUnit.DAYS))
                .status(MatchStatus.FINISHED).homeScore(1).awayScore(0)
                .build());
    }

    private static CouponSelection pick(Match m, SettlementResult r, String odds) {
        return CouponSelection.builder().match(m).marketName("ML").outcome("home").selectionLabel("Ev sahibi")
                .odds(new BigDecimal(odds)).scored(true).settlement(r).build();
    }

    private void coupon(User u, CouponSelection... picks) {
        Coupon c = Coupon.builder().user(u).context(CouponContext.GLOBAL).stakeAmount(100)
                .status(CouponStatus.SCORED).selectionsCount(picks.length).scoredCount(picks.length).build();
        for (CouponSelection p : picks) {
            p.setCoupon(c);
            c.getSelections().add(p);
        }
        couponRepository.save(c);
    }
}
