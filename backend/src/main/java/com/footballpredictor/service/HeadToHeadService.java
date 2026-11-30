package com.footballpredictor.service;

import com.footballpredictor.dto.response.HeadToHeadResponse;
import com.footballpredictor.entity.CouponSelection;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.User;
import com.footballpredictor.entity.UserScore;
import com.footballpredictor.enums.SettlementResult;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.BlockedUserRepository;
import com.footballpredictor.repository.CouponRepository;
import com.footballpredictor.repository.CouponSelectionRepository;
import com.footballpredictor.repository.FriendLinkRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.repository.UserScoreRepository;
import com.footballpredictor.service.premium.PremiumBadgeService;
import com.footballpredictor.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Premium feature: head-to-head comparison with a friend. Only settled picks (finished matches) are
 * used, so nothing reveals open coupons. It is purely informational and gives no gameplay advantage.
 */
@Service
@RequiredArgsConstructor
public class HeadToHeadService {

    private static final int RECENT_LIMIT = 10;

    private final UserRepository userRepository;
    private final FriendLinkRepository friendLinkRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final CouponSelectionRepository couponSelectionRepository;
    private final CouponRepository couponRepository;
    private final UserScoreRepository userScoreRepository;
    private final PremiumService premiumService;
    private final PremiumBadgeService premiumBadgeService;

    @Transactional(readOnly = true)
    public HeadToHeadResponse compare(User viewer, Long friendId) {
        if (!premiumService.isPremium(viewer)) {
            throw new ApiException("Arkadaşla karşılaştırma Premium özelliğidir",
                    HttpStatus.FORBIDDEN, PremiumService.PREMIUM_REQUIRED);
        }
        User friend = userRepository.findById(friendId)
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (friend.getId().equals(viewer.getId())
                || !friendLinkRepository.areFriends(viewer.getId(), friend.getId())
                || blockedUserRepository.isBlockedEitherWay(viewer.getId(), friend.getId())) {
            throw new ApiException("Sadece arkadaşlarınla karşılaştırma yapabilirsin", HttpStatus.FORBIDDEN, "NOT_FRIENDS");
        }

        Long meId = viewer.getId();
        Long themId = friend.getId();
        List<CouponSelection> selections = couponSelectionRepository.findSettledByUserIds(List.of(meId, themId));

        // first (newest) settled pick per match and user; a user can have the same match in several coupons
        Map<Long, CouponSelection> mine = new LinkedHashMap<>();
        Map<Long, CouponSelection> theirs = new LinkedHashMap<>();
        for (CouponSelection s : selections) {
            Map<Long, CouponSelection> target = s.getCoupon().getUser().getId().equals(meId) ? mine : theirs;
            target.putIfAbsent(s.getMatch().getId(), s);
        }

        int common = 0, meAhead = 0, friendAhead = 0, draws = 0;
        List<HeadToHeadResponse.CommonMatch> recent = new ArrayList<>();
        for (Map.Entry<Long, CouponSelection> e : mine.entrySet()) {
            CouponSelection a = e.getValue();
            CouponSelection b = theirs.get(e.getKey());
            if (b == null || neutral(a.getSettlement()) || neutral(b.getSettlement())) {
                continue;
            }
            common++;
            boolean aw = a.getSettlement().isWinning();
            boolean bw = b.getSettlement().isWinning();
            if (aw && !bw) meAhead++;
            else if (bw && !aw) friendAhead++;
            else draws++;
            if (recent.size() < RECENT_LIMIT) {
                Match m = a.getMatch();
                recent.add(HeadToHeadResponse.CommonMatch.builder()
                        .matchId(m.getId())
                        .homeTeam(m.getHomeTeam())
                        .awayTeam(m.getAwayTeam())
                        .kickoffAt(m.getKickoffAt())
                        .homeScore(m.getHomeScore())
                        .awayScore(m.getAwayScore())
                        .myPick(label(a))
                        .myResult(a.getSettlement())
                        .friendPick(label(b))
                        .friendResult(b.getSettlement())
                        .build());
            }
        }

        Map<Long, Object[]> coupons = new LinkedHashMap<>();
        for (Object[] row : couponRepository.scoredCouponStats(List.of(meId, themId))) {
            coupons.put(((Number) row[0]).longValue(), row);
        }
        Set<Long> premium = premiumBadgeService.premiumUserIds(List.of(meId, themId));

        return HeadToHeadResponse.builder()
                .me(side(viewer, mine.values(), coupons.get(meId), premium.contains(meId)))
                .friend(side(friend, theirs.values(), coupons.get(themId), premium.contains(themId)))
                .commonMatches(common)
                .meAhead(meAhead)
                .friendAhead(friendAhead)
                .draws(draws)
                .recent(recent)
                .build();
    }

    private HeadToHeadResponse.Side side(User user, java.util.Collection<CouponSelection> picks, Object[] coupons, boolean premium) {
        int settled = 0, won = 0;
        BigDecimal best = null;
        for (CouponSelection s : picks) {
            if (neutral(s.getSettlement())) continue;
            settled++;
            if (s.getSettlement().isWinning()) {
                won++;
                if (s.getOdds() != null && (best == null || s.getOdds().compareTo(best) > 0)) best = s.getOdds();
            }
        }
        Optional<UserScore> score = user.getLeague() == null ? Optional.empty()
                : userScoreRepository.findGlobalAllTimeByUserId(user.getId(), user.getLeague().getId());
        double hitRate = settled == 0 ? 0 : BigDecimal.valueOf(won * 100.0 / settled).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return HeadToHeadResponse.Side.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .premium(premium)
                .totalPoints(score.map(UserScore::getTotalPoints).orElse(0))
                .globalRank(score.map(userScoreRepository::liveRank).orElse(null))
                .settledPicks(settled)
                .wonPicks(won)
                .hitRate(hitRate)
                .scoredCoupons(coupons == null ? 0 : ((Number) coupons[1]).intValue())
                .wonCoupons(coupons == null ? 0 : ((Number) coupons[2]).intValue())
                .couponPoints(coupons == null ? 0 : ((Number) coupons[3]).intValue())
                .bestWinningOdds(best == null ? null : best.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .build();
    }

    /** Void / push picks returned the stake: they count for nobody. */
    private static boolean neutral(SettlementResult r) {
        return r == SettlementResult.VOID || r == SettlementResult.PUSH;
    }

    private static String label(CouponSelection s) {
        if (s.getSelectionLabel() != null) return s.getSelectionLabel();
        if (s.getPredictedHomeScore() != null && s.getPredictedAwayScore() != null) {
            return s.getPredictedHomeScore() + "-" + s.getPredictedAwayScore();
        }
        return s.getPick() != null ? s.getPick().name() : "-";
    }
}
