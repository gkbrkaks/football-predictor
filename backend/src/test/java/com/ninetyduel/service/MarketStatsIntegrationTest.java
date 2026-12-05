package com.ninetyduel.service;

import com.ninetyduel.dto.request.CouponSelectionRequest;
import com.ninetyduel.dto.request.CouponSubmitRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.response.CouponResponse;
import com.ninetyduel.dto.response.MarketStatsResponse;
import com.ninetyduel.dto.response.OddsMarketGroupResponse;
import com.ninetyduel.dto.response.OddsOptionResponse;
import com.ninetyduel.entity.CouponSelection;
import com.ninetyduel.entity.Match;
import com.ninetyduel.entity.Subscription;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.enums.SettlementResult;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.CouponSelectionRepository;
import com.ninetyduel.repository.MatchRepository;
import com.ninetyduel.repository.SubscriptionRepository;
import com.ninetyduel.repository.UserRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class MarketStatsIntegrationTest {

    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired CouponService couponService;
    @Autowired MarketStatsService marketStatsService;
    @Autowired MatchRepository matchRepository;
    @Autowired MatchOddsStore matchOddsStore;
    @Autowired CouponSelectionRepository couponSelectionRepository;
    @Autowired SubscriptionRepository subscriptionRepository;

    @Test
    void hitRatePerBetType() {
        User ali = register("ali");
        premium(ali);

        // 3 match-result picks: won, won, lost => 2/3
        CouponResponse ml = couponService.submitGlobal(ali, coupon(List.of(match(), match(), match()),
                "Match Winner", "", "home"));
        settle(ml, SettlementResult.WON, SettlementResult.WON, SettlementResult.LOST);
        // 3 over/under picks: half won (counts as won), void (refund), still open
        CouponResponse ou = couponService.submitGlobal(ali, coupon(List.of(match(), match(), match()),
                "Goals Over/Under", "2.5", "over"));
        settle(ou, SettlementResult.HALF_WON, SettlementResult.VOID, null);

        MarketStatsResponse stats = marketStatsService.myStats(ali);

        assertThat(stats.getDays()).isEqualTo(couponService.getHistoryDays());
        assertThat(stats.getMarkets()).extracting(MarketStatsResponse.Row::getMarketType)
                .containsExactly("MATCH_WINNER", "OVER_UNDER");
        MarketStatsResponse.Row winner = stats.getMarkets().get(0);
        assertThat(winner.getPlayed()).isEqualTo(3);
        assertThat(winner.getWon()).isEqualTo(2);
        assertThat(winner.getLost()).isEqualTo(1);
        assertThat(winner.getAccuracy()).isEqualTo(66.7);
        MarketStatsResponse.Row ouRow = stats.getMarkets().get(1);
        assertThat(ouRow.getPlayed()).isEqualTo(1);
        assertThat(ouRow.getWon()).isEqualTo(1);
        assertThat(ouRow.getRefunded()).isEqualTo(1);
        assertThat(ouRow.getPending()).isEqualTo(1);
        assertThat(ouRow.getAccuracy()).isEqualTo(100.0);
        assertThat(stats.getTotal().getPlayed()).isEqualTo(4);
        assertThat(stats.getTotal().getWon()).isEqualTo(3);
        assertThat(stats.getTotal().getAccuracy()).isEqualTo(75.0);
    }

    @Test
    void emptyForNewPremiumUserAndRefusedForFreeUsers() {
        User ali = register("ali");
        assertThatThrownBy(() -> marketStatsService.myStats(ali))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("PREMIUM_REQUIRED");
        premium(ali);
        MarketStatsResponse stats = marketStatsService.myStats(ali);
        assertThat(stats.getMarkets()).isEmpty();
        assertThat(stats.getTotal().getAccuracy()).isNull();
    }

    private void settle(CouponResponse coupon, SettlementResult... results) {
        List<CouponSelection> rows = couponSelectionRepository.findByCouponIdOrderByCreatedAtAsc(coupon.getId());
        rows.sort(java.util.Comparator.comparing(CouponSelection::getId));
        for (int i = 0; i < results.length; i++) {
            rows.get(i).setSettlement(results[i]);
            rows.get(i).setScored(results[i] != null);
        }
        couponSelectionRepository.saveAll(rows);
    }

    private Match match() {
        Match match = matchRepository.save(Match.builder()
                .externalId("ms-" + UUID.randomUUID()).homeTeam("Home").awayTeam("Away")
                .kickoffAt(Instant.now().plus(1, ChronoUnit.DAYS)).status(MatchStatus.SCHEDULED).build());
        matchOddsStore.persist(match, List.of(
                group("Match Winner", "", "home"),
                group("Goals Over/Under", "2.5", "over")));
        return match;
    }

    private static OddsMarketGroupResponse group(String market, String line, String outcome) {
        return OddsMarketGroupResponse.builder().marketName(market).options(List.of(OddsOptionResponse.builder()
                .key(key(market, line, outcome)).bookmaker("Bet365").marketName(market).outcome(outcome)
                .lineValue(line.isEmpty() ? null : line).label(outcome + " @ 2.00").odds(new BigDecimal("2.00"))
                .build())).build();
    }

    private static String key(String market, String line, String outcome) {
        return "Bet365|" + market + "|" + line + "|" + outcome;
    }

    private static CouponSubmitRequest coupon(List<Match> matches, String market, String line, String outcome) {
        List<CouponSelectionRequest> selections = new ArrayList<>();
        for (Match m : matches) {
            CouponSelectionRequest s = new CouponSelectionRequest();
            s.setMatchId(m.getId());
            s.setSelectionKey(key(market, line, outcome));
            s.setOdds(new BigDecimal("2.00"));
            selections.add(s);
        }
        CouponSubmitRequest r = new CouponSubmitRequest();
        r.setStakeAmount(100);
        r.setSelections(selections);
        return r;
    }

    private void premium(User u) {
        subscriptionRepository.save(Subscription.builder().user(u).platform(StorePlatform.APPLE)
                .storeId("ms-" + u.getId()).productId("premium.monthly").status(SubscriptionStatus.ACTIVE)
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
}
