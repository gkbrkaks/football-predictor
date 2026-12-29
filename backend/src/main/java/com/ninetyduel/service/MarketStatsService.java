package com.ninetyduel.service;

import com.ninetyduel.dto.response.MarketStatsResponse;
import com.ninetyduel.dto.response.MarketStatsResponse.Row;
import com.ninetyduel.entity.CouponSelection;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.MarketType;
import com.ninetyduel.enums.SettlementResult;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.CouponSelectionRepository;
import com.ninetyduel.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Premium: the user's own hit rate per bet type (match result, over/under, HT/FT, ...) over the coupons
 * of the last {@code historyDays} days. Every pick counts, also when the same match is in several coupons.
 * Purely informational: it gives no gameplay advantage.
 */
@Service
@RequiredArgsConstructor
public class MarketStatsService {

    private final CouponSelectionRepository couponSelectionRepository;
    private final CouponService couponService;
    private final PremiumService premiumService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public MarketStatsResponse myStats(User user) {
        if (!premiumService.isPremium(user)) {
            throw new ApiException("Bahis türü istatistikleri Premium özelliğidir",
                    HttpStatus.FORBIDDEN, PremiumService.PREMIUM_REQUIRED);
        }
        return compute(user.getId());
    }

    /** Pick accuracy by market type over the coupon history window (no premium check: used for profiles). */
    @Transactional(readOnly = true)
    public MarketStatsResponse compute(Long userId) {
        int days = couponService.getHistoryDays();
        Instant since = Instant.now(clock).minus(days, ChronoUnit.DAYS);

        Counter total = new Counter(null, null);
        Map<MarketType, Counter> byType = new LinkedHashMap<>();
        for (CouponSelection s : couponSelectionRepository.findByUserSince(userId, since)) {
            MarketType type = MarketType.classify(s.getMarketName());
            if (!type.isSupported()) {
                continue; // legacy picks on markets that are no longer offered
            }
            byType.computeIfAbsent(type, t -> new Counter(t, s.getMarketName())).add(s);
            total.add(s);
        }

        List<Row> rows = byType.values().stream()
                .map(Counter::toRow)
                .sorted(Comparator.comparingInt((Row r) -> r.getPlayed() + r.getPending()).reversed()
                        .thenComparing(Row::getMarketType))
                .toList();
        return MarketStatsResponse.builder()
                .days(days)
                .since(since)
                .total(total.toRow())
                .markets(rows)
                .build();
    }

    private static final class Counter {
        private final MarketType type;
        private final String marketName;
        private int won;
        private int lost;
        private int refunded;
        private int pending;

        Counter(MarketType type, String marketName) {
            this.type = type;
            this.marketName = marketName;
        }

        void add(CouponSelection s) {
            SettlementResult r = s.getSettlement();
            if (r == null) {
                pending++;
            } else if (r == SettlementResult.VOID || r == SettlementResult.PUSH) {
                refunded++;
            } else if (r.isWinning()) {
                won++;
            } else {
                lost++;
            }
        }

        Row toRow() {
            int played = won + lost;
            Double accuracy = played == 0 ? null : BigDecimal.valueOf(won * 100.0 / played)
                    .setScale(1, RoundingMode.HALF_UP).doubleValue();
            return Row.builder()
                    .marketType(type != null ? type.name() : null)
                    .marketName(marketName)
                    .played(played)
                    .won(won)
                    .lost(lost)
                    .refunded(refunded)
                    .pending(pending)
                    .accuracy(accuracy)
                    .build();
        }
    }
}
