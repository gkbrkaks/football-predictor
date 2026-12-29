package com.ninetyduel.service;

import com.ninetyduel.dto.request.CouponSelectionRequest;
import com.ninetyduel.dto.request.CouponSubmitRequest;
import com.ninetyduel.dto.response.CouponResponse;
import com.ninetyduel.dto.response.CouponSelectionResponse;
import com.ninetyduel.dto.response.OddsOptionResponse;
import com.ninetyduel.service.odds.OddsQuoteValidator;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.CouponContext;
import com.ninetyduel.enums.CouponStatus;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.CouponRepository;
import com.ninetyduel.repository.CouponSelectionRepository;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class CouponService {

    /** Coupons are listed and kept for this many days (one month), then deleted by CouponRetentionScheduler. */
    public static final int DEFAULT_HISTORY_DAYS = 30;

    @org.springframework.beans.factory.annotation.Value("${coupons.history-days:" + DEFAULT_HISTORY_DAYS + "}")
    private int historyDays = DEFAULT_HISTORY_DAYS;

    private final CouponRepository couponRepository;
    private final CouponSelectionRepository selectionRepository;
    private final MatchRepository matchRepository;
    private final CreditWalletService creditWalletService;
    private final DemoRoundService demoRoundService;
    private final GlobalLeagueService globalLeagueService;
    private final LeagueMembershipService leagueMembershipService;
    private final LeagueMemberRepository leagueMemberRepository;
    private final GamificationService gamificationService;
    private final OddsQuoteValidator oddsQuoteValidator;
    private final com.ninetyduel.service.premium.LeagueAccessService leagueAccessService;
    private final com.ninetyduel.service.premium.PremiumService premiumService;
    private final com.ninetyduel.repository.UserRepository userRepository;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final com.ninetyduel.repository.BlockedUserRepository blockedUserRepository;

    @Transactional(readOnly = true)
    public List<CouponResponse> getHistory(User user) {
        Instant since = Instant.now().minus(historyDays, ChronoUnit.DAYS);
        return couponRepository.findByUserAndCreatedAtAfterOrderByCreatedAtDesc(user, since).stream()
                .map(this::toResponse)
                .toList();
    }

    public int getHistoryDays() {
        return historyDays;
    }

    /**
     * Premium: any player's coupons of the last {@code historyDays} days (open ones included): their global
     * league coupons, and coupons of private / public leagues both players are in. Blocked players excluded.
     */
    @Transactional(readOnly = true)
    public List<CouponResponse> getFriendCoupons(User viewer, Long targetId) {
        if (!premiumService.isPremium(viewer)) {
            throw new ApiException("Diğer oyuncuların kuponlarını görmek Premium özelliğidir",
                    HttpStatus.FORBIDDEN, com.ninetyduel.service.premium.PremiumService.PREMIUM_REQUIRED);
        }
        User target = userRepository.findById(targetId)
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        if (!target.getId().equals(viewer.getId())
                && blockedUserRepository.isBlockedEitherWay(viewer.getId(), target.getId())) {
            throw new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND);
        }
        java.util.Set<Long> sharedLeagueIds = sharedLeagueIds(viewer, target);
        Instant since = Instant.now().minus(historyDays, ChronoUnit.DAYS);
        return couponRepository.findByUserAndCreatedAtAfterOrderByCreatedAtDesc(target, since).stream()
                .filter(c -> isVisible(c, sharedLeagueIds))
                .map(this::toResponse)
                .toList();
    }

    /** Leagues both players are in (the global league included). */
    public java.util.Set<Long> sharedLeagueIds(User a, User b) {
        java.util.Set<Long> ids = new HashSet<>();
        leagueMemberRepository.findByUser(a).forEach(m -> ids.add(m.getLeague().getId()));
        java.util.Set<Long> other = new HashSet<>();
        leagueMemberRepository.findByUser(b).forEach(m -> other.add(m.getLeague().getId()));
        ids.retainAll(other);
        return ids;
    }

    /** Global league coupons are visible to every premium player; league coupons only to that league's members. */
    public static boolean isVisible(Coupon c, java.util.Set<Long> sharedLeagueIds) {
        return c.getContext() == CouponContext.GLOBAL
                || (c.getLeague() != null && sharedLeagueIds.contains(c.getLeague().getId()));
    }

    @Transactional
    public int purgeExpiredHistory() {
        Instant cutoff = Instant.now().minus(historyDays, ChronoUnit.DAYS);
        couponRepository.deleteSelectionsOfScoredCreatedBefore(cutoff);
        return couponRepository.deleteScoredCreatedBefore(cutoff);
    }

    @Transactional
    public CouponResponse submitGlobal(User user, CouponSubmitRequest request) {
        League global = globalLeagueService.getGlobalLeague();
        CreditWallet wallet = creditWalletService.ensureGlobalWallet(user);
        return submit(user, request, CouponContext.GLOBAL, global, wallet);
    }

    @Transactional
    public CouponResponse submitPrivate(User user, Long leagueId, CouponSubmitRequest request) {
        League league = resolveLeague(leagueId, LeagueType.PRIVATE);
        assertMember(user, league);
        leagueAccessService.assertCanPlay(user, league);
        CreditWallet wallet = creditWalletService.ensureLeagueWallet(user, league);
        return submit(user, request, CouponContext.PRIVATE_LEAGUE, league, wallet);
    }

    @Transactional
    public CouponResponse submitPublic(User user, Long leagueId, CouponSubmitRequest request) {
        League league = resolveLeague(leagueId, LeagueType.PUBLIC);
        assertMember(user, league);
        leagueAccessService.assertCanPlay(user, league);
        CreditWallet wallet = creditWalletService.ensureLeagueWallet(user, league);
        return submit(user, request, CouponContext.PUBLIC_LEAGUE, league, wallet);
    }

    private CouponResponse submit(User user, CouponSubmitRequest request, CouponContext context,
                                  League league, CreditWallet wallet) {
        if (request.getSelections() == null || request.getSelections().isEmpty()) {
            throw new ApiException("En az bir maç seçmelisin", HttpStatus.BAD_REQUEST);
        }

        demoRoundService.assertCanSubmit();
        int stake = request.getStakeAmount();

        Coupon coupon = Coupon.builder()
                .user(user)
                .league(league.getLeagueType() == LeagueType.GLOBAL ? null : league)
                .context(context)
                .stakeAmount(stake)
                .status(CouponStatus.SUBMITTED)
                .selectionsCount(request.getSelections().size())
                .build();

        coupon = couponRepository.save(coupon);

        Set<Long> matchIds = new HashSet<>();
        List<CouponSelection> selections = new ArrayList<>();
        for (CouponSelectionRequest item : request.getSelections()) {
            if (!matchIds.add(item.getMatchId())) {
                throw new ApiException("Aynı maç kupona birden fazla eklenemez", HttpStatus.BAD_REQUEST);
            }
            selections.add(buildSelection(user, coupon, context, league, item));
        }
        coupon.getSelections().addAll(selections);
        couponRepository.save(coupon);

        int remaining = creditWalletService.deductStake(wallet, stake, coupon.getId());

        gamificationService.onCouponSubmitted(user);
        demoRoundService.onCouponSubmitted();
        events.publishEvent(new CouponSubmittedEvent(coupon.getId(), user.getId()));

        CouponResponse response = toResponse(coupon);
        response.setRemainingCredits(remaining);
        return response;
    }

    private CouponSelection buildSelection(User user, Coupon coupon, CouponContext context,
                                           League league, CouponSelectionRequest item) {
        // A match may appear in any number of coupons; only twice in the same coupon is refused (see submit()).
        Match match = matchRepository.findById(item.getMatchId())
                .orElseThrow(() -> new ApiException("Maç bulunamadı", HttpStatus.NOT_FOUND));

        if (!demoRoundService.isEnabled() && match.hasStarted()) {
            throw new ApiException("Maç başlamış: " + match.getHomeTeam(), HttpStatus.CONFLICT);
        }
        if (match.getStatus() == MatchStatus.FINISHED) {
            throw new ApiException("Maç bitmiş: " + match.getHomeTeam(), HttpStatus.CONFLICT);
        }
        if (match.getStatus().isVoid() || match.getStatus() == MatchStatus.POSTPONED) {
            throw new ApiException("Bu maç ertelendi veya iptal edildi: " + match.getHomeTeam(), HttpStatus.CONFLICT);
        }

        OddsOptionResponse option = oddsQuoteValidator.resolve(match, item.getSelectionKey(), item.getOdds());
        int[] predictedScore = OddsQuoteValidator.parseCorrectScore(option);

        return CouponSelection.builder()
                .coupon(coupon)
                .match(match)
                .pick(option.getPick())
                .bookmaker(option.getBookmaker())
                .marketName(option.getMarketName())
                .selectionKey(option.getKey())
                .selectionLabel(OddsQuoteValidator.buildSelectionLabel(option))
                .outcome(option.getOutcome())
                .lineValue(option.getLineValue())
                .odds(option.getOdds())
                .predictedHomeScore(predictedScore != null ? predictedScore[0] : null)
                .predictedAwayScore(predictedScore != null ? predictedScore[1] : null)
                .build();
    }

    private League resolveLeague(Long leagueId, LeagueType expectedType) {
        League league = globalLeagueService.resolveLeague(leagueId);
        if (league.getLeagueType() != expectedType) {
            throw new ApiException("Lig tipi uyuşmuyor", HttpStatus.BAD_REQUEST);
        }
        return league;
    }

    private void assertMember(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            return;
        }
        if (!leagueMemberRepository.existsByLeagueAndUser(league, user)) {
            throw new ApiException("Bu ligin üyesi değilsin", HttpStatus.FORBIDDEN);
        }
    }

    private CouponResponse toResponse(Coupon coupon) {
        League league = coupon.getLeague();
        List<CouponSelectionResponse> selections = selectionRepository
                .findByCouponIdOrderByCreatedAtAsc(coupon.getId()).stream()
                .map(s -> CouponSelectionResponse.builder()
                        .id(s.getId())
                        .matchId(s.getMatch().getId())
                        .homeTeam(s.getMatch().getHomeTeam())
                        .awayTeam(s.getMatch().getAwayTeam())
                        .pick(s.getPick())
                        .bookmaker(s.getBookmaker())
                        .marketName(s.getMarketName())
                        .selectionKey(s.getSelectionKey())
                        .selectionLabel(s.getSelectionLabel())
                        .outcome(s.getOutcome())
                        .lineValue(s.getLineValue())
                        .odds(s.getOdds())
                        .predictedHomeScore(s.getPredictedHomeScore())
                        .predictedAwayScore(s.getPredictedAwayScore())
                        .points(s.getPoints())
                        .scored(s.isScored())
                        .settlement(s.getSettlement())
                        .matchStatus(s.getMatch().getStatus())
                        .homeScore(s.getMatch().getHomeScore())
                        .awayScore(s.getMatch().getAwayScore())
                        .htHomeScore(s.getMatch().getHtHomeScore())
                        .htAwayScore(s.getMatch().getHtAwayScore())
                        .build())
                .toList();

        return CouponResponse.builder()
                .id(coupon.getId())
                .context(coupon.getContext())
                .leagueId(league != null ? league.getId() : null)
                .leagueName(league != null ? league.getName() : "Global Lig")
                .stakeAmount(coupon.getStakeAmount())
                .totalPoints(coupon.getTotalPoints())
                .potentialPoints(coupon.getStatus() == CouponStatus.SCORED ? null
                        : potentialPoints(coupon.getStakeAmount(), selections))
                .status(coupon.getStatus())
                .selectionsCount(coupon.getSelectionsCount())
                .scoredCount(coupon.getScoredCount())
                .won(resolveWon(coupon, selections))
                .selections(selections)
                .createdAt(coupon.getCreatedAt())
                .build();
    }

    /** Same rounding as scoring: stake x combined multiplier, open selections counted as won. */
    static int potentialPoints(int stake, List<CouponSelectionResponse> selections) {
        java.math.BigDecimal product = java.math.BigDecimal.ONE;
        for (CouponSelectionResponse s : selections) {
            java.math.BigDecimal odds = s.getOdds() != null ? s.getOdds() : java.math.BigDecimal.ONE;
            java.math.BigDecimal m;
            if (!s.isScored()) {
                m = odds;
            } else if (s.getSettlement() != null) {
                m = s.getSettlement().multiplier(odds);
            } else {
                m = s.getPoints() > 0 ? odds : java.math.BigDecimal.ZERO;
            }
            product = product.multiply(m);
        }
        return product.multiply(java.math.BigDecimal.valueOf(stake))
                .setScale(0, java.math.RoundingMode.HALF_UP).intValue();
    }

    private Boolean resolveWon(Coupon coupon, List<CouponSelectionResponse> selections) {
        if (coupon.getStatus() != CouponStatus.SCORED) {
            return null;
        }
        return coupon.getTotalPoints() > 0;
    }
}
