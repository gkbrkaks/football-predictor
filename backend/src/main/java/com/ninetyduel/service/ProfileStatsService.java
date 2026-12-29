package com.ninetyduel.service;

import com.ninetyduel.dto.response.MarketStatsResponse;
import com.ninetyduel.dto.response.PublicStatsResponse;
import com.ninetyduel.entity.Coupon;
import com.ninetyduel.entity.CouponSelection;
import com.ninetyduel.entity.UserStats;
import com.ninetyduel.enums.CouponStatus;
import com.ninetyduel.enums.SettlementResult;
import com.ninetyduel.repository.CouponRepository;
import com.ninetyduel.repository.UserStatsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;

/** Public coupon statistics: last 30 days from the coupon history, all time from the counters in user_stats. */
@Service
@RequiredArgsConstructor
public class ProfileStatsService {

    static final int BEST_MARKET_MIN_PICKS = 3;

    private final CouponRepository couponRepository;
    private final UserStatsRepository userStatsRepository;
    private final CouponService couponService;
    private final MarketStatsService marketStatsService;
    private final com.ninetyduel.repository.UserRepository userRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PublicStatsResponse stats(Long userId) {
        return PublicStatsResponse.builder()
                .last30Days(last30Days(userId))
                .allTime(allTime(userId))
                .build();
    }

    private PublicStatsResponse.Period last30Days(Long userId) {
        Instant since = Instant.now(clock).minus(couponService.getHistoryDays(), ChronoUnit.DAYS);
        int coupons = 0, won = 0, lost = 0, pending = 0;
        BigDecimal oddsSum = BigDecimal.ZERO;
        int oddsCount = 0;
        var user = userRepository.getReferenceById(userId);
        for (Coupon c : couponRepository.findByUserAndCreatedAtAfterOrderByCreatedAtDesc(user, since)) {
            coupons++;
            if (c.getStatus() != CouponStatus.SCORED) {
                pending++;
            } else if (c.getTotalPoints() > 0) {
                won++;
                BigDecimal odds = BigDecimal.valueOf(c.getTotalPoints())
                        .divide(BigDecimal.valueOf(Math.max(1, c.getStakeAmount())), 2, RoundingMode.HALF_UP);
                oddsSum = oddsSum.add(odds);
                oddsCount++;
            } else if (c.getSelections().stream().map(CouponSelection::getSettlement)
                    .anyMatch(r -> r == SettlementResult.LOST || r == SettlementResult.HALF_LOST)) {
                lost++;
            }
        }
        MarketStatsResponse markets = marketStatsService.compute(userId);
        MarketStatsResponse.Row bestMarket = markets.getMarkets().stream()
                .filter(r -> r.getPlayed() >= BEST_MARKET_MIN_PICKS && r.getAccuracy() != null)
                .max(Comparator.comparingDouble(MarketStatsResponse.Row::getAccuracy)
                        .thenComparingInt(MarketStatsResponse.Row::getPlayed))
                .orElse(null);
        return PublicStatsResponse.Period.builder()
                .coupons(coupons)
                .won(won)
                .lost(lost)
                .pending(pending)
                .couponWinRate(rate(won, won + lost))
                .pickAccuracy(markets.getTotal().getAccuracy())
                .avgWonOdds(average(oddsSum, oddsCount))
                .bestMarketType(bestMarket != null ? bestMarket.getMarketType() : null)
                .bestMarketAccuracy(bestMarket != null ? bestMarket.getAccuracy() : null)
                .build();
    }

    private PublicStatsResponse.Period allTime(Long userId) {
        UserStats s = userStatsRepository.findById(userId).orElse(null);
        if (s == null) {
            return PublicStatsResponse.Period.builder().build();
        }
        int pending = Math.max(0, s.getCouponsSubmitted() - s.getCouponsWon() - s.getCouponsLost());
        return PublicStatsResponse.Period.builder()
                .coupons(s.getCouponsSubmitted())
                .won(s.getCouponsWon())
                .lost(s.getCouponsLost())
                .pending(pending)
                .couponWinRate(rate(s.getCouponsWon(), s.getCouponsWon() + s.getCouponsLost()))
                .pickAccuracy(rate(s.getSelectionsWon(), s.getSelectionsWon() + s.getSelectionsLost()))
                .avgWonOdds(average(s.getWonOddsSum(), s.getWonOddsCount()))
                .build();
    }

    static BigDecimal average(BigDecimal sum, int count) {
        if (sum == null || count <= 0) {
            return null;
        }
        return sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    static Double rate(int part, int whole) {
        if (whole <= 0) {
            return null;
        }
        return BigDecimal.valueOf(part * 100.0 / whole).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
