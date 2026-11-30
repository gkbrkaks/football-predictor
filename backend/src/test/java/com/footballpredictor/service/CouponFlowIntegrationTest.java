package com.footballpredictor.service;

import com.footballpredictor.dto.request.CouponSelectionRequest;
import com.footballpredictor.dto.request.CouponSubmitRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.CouponResponse;
import com.footballpredictor.dto.response.OddsMarketGroupResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.CouponStatus;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.enums.PredictionPick;
import com.footballpredictor.enums.SettlementResult;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.CouponRepository;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.service.odds.MatchOddsStore;
import org.junit.jupiter.api.BeforeEach;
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

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CouponFlowIntegrationTest {

    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired MatchRepository matchRepository;
    @Autowired CouponRepository couponRepository;
    @Autowired CouponService couponService;
    @Autowired CreditWalletService creditWalletService;
    @Autowired ScoringService scoringService;
    @Autowired MatchOddsStore matchOddsStore;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private User user;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("u" + suffix);
        req.setEmail(suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        user = userRepository.findByEmail(suffix + "@test.dev").orElseThrow();
    }

    @Test
    void tamperedOddsAreRejectedAndNoCreditIsTaken() {
        Match match = matchWithOdds("2.00");
        int before = balance();

        assertThatThrownBy(() -> couponService.submitGlobal(user, coupon(match, "home", "50.00")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Oran değişti");
        assertThat(balance()).isEqualTo(before);
    }

    @Test
    void sameMatchCanBePlayedInSeveralCouponsButOnlyOnceInACoupon() {
        Match match = matchWithOdds("2.00");
        Match other = matchWithOdds("1.50");
        int before = balance();

        CouponResponse first = couponService.submitGlobal(user, coupon(match, "home", "2.00"));
        CouponSubmitRequest second = new CouponSubmitRequest();
        second.setStakeAmount(100);
        second.setSelections(List.of(selection(match, "away", "3.00"), selection(other, "home", "1.50")));
        CouponResponse again = couponService.submitGlobal(user, second);
        assertThat(again.getId()).isNotEqualTo(first.getId());
        assertThat(balance()).isEqualTo(before - 200);

        CouponSubmitRequest twice = new CouponSubmitRequest();
        twice.setStakeAmount(100);
        twice.setSelections(List.of(selection(match, "home", "2.00"), selection(match, "away", "3.00")));
        assertThatThrownBy(() -> couponService.submitGlobal(user, twice))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("birden fazla");
        assertThat(balance()).isEqualTo(before - 200);
    }

    @Test
    void couponHistoryCoversTheLastMonth() {
        CouponResponse recent = couponService.submitGlobal(user, coupon(matchWithOdds("2.00"), "home", "2.00"));
        CouponResponse old = couponService.submitGlobal(user, coupon(matchWithOdds("2.00"), "home", "2.00"));
        CouponResponse expired = couponService.submitGlobal(user, coupon(matchWithOdds("2.00"), "home", "2.00"));
        jdbc.update("UPDATE coupons SET created_at = ? WHERE id = ?", java.sql.Timestamp.from(Instant.now().minus(20, ChronoUnit.DAYS)), old.getId());
        jdbc.update("UPDATE coupons SET created_at = ?, status = 'SCORED' WHERE id = ?", java.sql.Timestamp.from(Instant.now().minus(40, ChronoUnit.DAYS)), expired.getId());

        assertThat(couponService.getHistory(user)).extracting(CouponResponse::getId)
                .contains(recent.getId(), old.getId())
                .doesNotContain(expired.getId());
        assertThat(couponService.purgeExpiredHistory()).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM coupons WHERE id = ?", Long.class, expired.getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM coupon_selections WHERE coupon_id = ?", Long.class, expired.getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM coupons WHERE id = ?", Long.class, old.getId())).isEqualTo(1);
    }

    @Test
    void postponedMatchCannotBeAddedToCoupon() {
        Match match = matchWithOdds("2.00");
        match.setStatus(MatchStatus.POSTPONED);
        matchRepository.save(match);

        assertThatThrownBy(() -> couponService.submitGlobal(user, coupon(match, "home", "2.00")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ertelendi");
    }

    @Test
    void winningCouponPaysServerOdds() {
        Match m1 = matchWithOdds("2.00");
        Match m2 = matchWithOdds("1.50");
        int before = balance();

        CouponSubmitRequest req = new CouponSubmitRequest();
        req.setStakeAmount(100);
        req.setSelections(List.of(selection(m1, "home", "2.00"), selection(m2, "home", "1.50")));
        CouponResponse coupon = couponService.submitGlobal(user, req);
        assertThat(balance()).isEqualTo(before - 100);

        finish(m1, 2, 0);
        finish(m2, 1, 0);

        var saved = couponRepository.findById(coupon.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(CouponStatus.SCORED);
        assertThat(saved.getTotalPoints()).isEqualTo(300); // 100 * 2.00 * 1.50
    }

    @Test
    void cancelledMatchIsVoidedAndCouponRefunded() {
        Match match = matchWithOdds("2.00");
        int before = balance();
        CouponResponse coupon = couponService.submitGlobal(user, coupon(match, "home", "2.00"));

        match.setStatus(MatchStatus.CANCELLED);
        matchRepository.save(match);
        scoringService.scoreFinishedMatch(match);

        var saved = couponRepository.findById(coupon.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(CouponStatus.SCORED);
        assertThat(saved.getTotalPoints()).isZero();
        assertThat(saved.getSelections().get(0).getSettlement()).isEqualTo(SettlementResult.VOID);
        assertThat(balance()).isEqualTo(before);
    }

    @Test
    void voidSelectionCountsAsOddsOneInAccumulator() {
        Match m1 = matchWithOdds("2.00");
        Match m2 = matchWithOdds("3.00");
        CouponSubmitRequest req = new CouponSubmitRequest();
        req.setStakeAmount(100);
        req.setSelections(List.of(selection(m1, "home", "2.00"), selection(m2, "home", "3.00")));
        CouponResponse coupon = couponService.submitGlobal(user, req);

        finish(m1, 1, 0);
        m2.setStatus(MatchStatus.CANCELLED);
        matchRepository.save(m2);
        scoringService.scoreFinishedMatch(m2);

        assertThat(couponRepository.findById(coupon.getId()).orElseThrow().getTotalPoints()).isEqualTo(200);
    }

    private int balance() {
        return creditWalletService.ensureGlobalWallet(user).getBalance();
    }

    private void finish(Match match, int home, int away) {
        match.setHomeScore(home);
        match.setAwayScore(away);
        match.setResult(home > away ? PredictionPick.H : home < away ? PredictionPick.A : PredictionPick.D);
        match.setStatus(MatchStatus.FINISHED);
        matchRepository.save(match);
        scoringService.scoreFinishedMatch(match);
    }

    private Match matchWithOdds(String homeOdds) {
        Match match = matchRepository.save(Match.builder()
                .externalId("t-" + UUID.randomUUID())
                .homeTeam("Home").awayTeam("Away")
                .kickoffAt(Instant.now().plus(1, ChronoUnit.DAYS))
                .status(MatchStatus.SCHEDULED)
                .build());
        matchOddsStore.persist(match, List.of(OddsMarketGroupResponse.builder()
                .marketName("ML")
                .options(List.of(
                        option("home", homeOdds, PredictionPick.H),
                        option("away", "3.00", PredictionPick.A)))
                .build()));
        return match;
    }

    private static OddsOptionResponse option(String outcome, String odds, PredictionPick pick) {
        return OddsOptionResponse.builder()
                .key("Bet365|ML||" + outcome).bookmaker("Bet365").marketName("ML")
                .outcome(outcome).label(outcome + " @ " + odds).odds(new BigDecimal(odds)).pick(pick)
                .build();
    }

    private static CouponSubmitRequest coupon(Match match, String outcome, String odds) {
        CouponSubmitRequest req = new CouponSubmitRequest();
        req.setStakeAmount(100);
        req.setSelections(List.of(selection(match, outcome, odds)));
        return req;
    }

    private static CouponSelectionRequest selection(Match match, String outcome, String odds) {
        CouponSelectionRequest s = new CouponSelectionRequest();
        s.setMatchId(match.getId());
        s.setSelectionKey("Bet365|ML||" + outcome);
        s.setOdds(new BigDecimal(odds));
        s.setMarketName("Something Else");   // ignored by the server
        s.setOutcome("away");                // ignored by the server
        return s;
    }
}
