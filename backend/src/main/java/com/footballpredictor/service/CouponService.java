package com.footballpredictor.service;

import com.footballpredictor.dto.request.CouponSelectionRequest;
import com.footballpredictor.dto.request.CouponSubmitRequest;
import com.footballpredictor.dto.response.CouponResponse;
import com.footballpredictor.dto.response.CouponSelectionResponse;
import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.service.odds.OddsQuoteValidator;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.CouponContext;
import com.footballpredictor.enums.CouponStatus;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.CouponRepository;
import com.footballpredictor.repository.CouponSelectionRepository;
import com.footballpredictor.repository.LeagueMemberRepository;
import com.footballpredictor.repository.MatchRepository;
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

    public static final int HISTORY_RETENTION_DAYS = 7;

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
    private final com.footballpredictor.service.premium.LeagueAccessService leagueAccessService;

    @Transactional(readOnly = true)
    public List<CouponResponse> getHistory(User user) {
        Instant since = Instant.now().minus(HISTORY_RETENTION_DAYS, ChronoUnit.DAYS);
        return couponRepository.findByUserAndCreatedAtAfterOrderByCreatedAtDesc(user, since).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public int purgeExpiredHistory() {
        Instant cutoff = Instant.now().minus(HISTORY_RETENTION_DAYS, ChronoUnit.DAYS);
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

        gamificationService.onPredictionSubmitted(user);
        demoRoundService.onCouponSubmitted();

        CouponResponse response = toResponse(coupon);
        response.setRemainingCredits(remaining);
        return response;
    }

    private CouponSelection buildSelection(User user, Coupon coupon, CouponContext context,
                                           League league, CouponSelectionRequest item) {
        Long leagueId = league.getLeagueType() == LeagueType.GLOBAL ? null : league.getId();

        if (couponRepository.existsActiveCouponForMatch(user, context, leagueId, item.getMatchId())) {
            throw new ApiException("Bu maç için bu alanda zaten kuponun var", HttpStatus.CONFLICT);
        }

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
                        .build())
                .toList();

        return CouponResponse.builder()
                .id(coupon.getId())
                .context(coupon.getContext())
                .leagueId(league != null ? league.getId() : null)
                .leagueName(league != null ? league.getName() : "Global Lig")
                .stakeAmount(coupon.getStakeAmount())
                .totalPoints(coupon.getTotalPoints())
                .status(coupon.getStatus())
                .selectionsCount(coupon.getSelectionsCount())
                .scoredCount(coupon.getScoredCount())
                .won(resolveWon(coupon, selections))
                .selections(selections)
                .createdAt(coupon.getCreatedAt())
                .build();
    }

    private Boolean resolveWon(Coupon coupon, List<CouponSelectionResponse> selections) {
        if (coupon.getStatus() != CouponStatus.SCORED) {
            return null;
        }
        return coupon.getTotalPoints() > 0;
    }
}
