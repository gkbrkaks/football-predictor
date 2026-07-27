package com.footballpredictor.service;

import com.footballpredictor.dto.response.HomeSummaryResponse;
import com.footballpredictor.dto.response.LastCouponSummary;
import com.footballpredictor.dto.response.LeagueCardSummary;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.CouponContext;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.enums.PeriodType;
import com.footballpredictor.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class HomeService {

    private final GlobalLeagueService globalLeagueService;
    private final LeagueMembershipService leagueMembershipService;
    private final CreditWalletRepository creditWalletRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final UserScoreRepository userScoreRepository;
    private final CouponRepository couponRepository;
    private final LeagueRepository leagueRepository;

    @Transactional(readOnly = true)
    public HomeSummaryResponse getSummary(User user) {
        return HomeSummaryResponse.builder()
                .global(buildGlobalCard(user))
                .privateLeague(buildPrivateCard(user))
                .publicLeague(buildPublicCard(user))
                .build();
    }

    private LeagueCardSummary buildGlobalCard(User user) {
        League global = globalLeagueService.getGlobalLeague();
        int balance = creditWalletRepository.findByUserAndLeagueTypeAndLeagueIsNull(user, LeagueType.GLOBAL)
                .map(CreditWallet::getBalance)
                .orElse(CreditWalletService.INITIAL_BALANCE);
        return LeagueCardSummary.builder()
                .leagueType(LeagueType.GLOBAL)
                .leagueId(global.getId())
                .leagueName(global.getName())
                .joined(true)
                .rank(getRank(user, global))
                .creditBalance(balance)
                .memberCount((int) leagueMemberRepository.countByLeague(global))
                .lastCoupon(getLastCoupon(user, CouponContext.GLOBAL, null))
                .canCreate(false)
                .canJoin(false)
                .build();
    }

    private LeagueCardSummary buildPrivateCard(User user) {
        Optional<League> leagueOpt = leagueMembershipService.getPrivateLeague(user);
        boolean joined = leagueOpt.isPresent();
        boolean canCreate = !joined
                && !leagueRepository.existsByOwnerAndLeagueType(user, LeagueType.PRIVATE);
        boolean canJoin = !joined && !canCreate;

        if (!joined) {
            return LeagueCardSummary.builder()
                    .leagueType(LeagueType.PRIVATE)
                    .joined(false)
                    .canCreate(canCreate)
                    .canJoin(canJoin)
                    .build();
        }

        League league = leagueOpt.get();
        int balance = creditWalletRepository.findByUserAndLeague(user, league)
                .map(CreditWallet::getBalance)
                .orElse(CreditWalletService.INITIAL_BALANCE);
        return LeagueCardSummary.builder()
                .leagueType(LeagueType.PRIVATE)
                .leagueId(league.getId())
                .leagueName(league.getName())
                .joined(true)
                .rank(getRank(user, league))
                .creditBalance(balance)
                .memberCount((int) leagueMemberRepository.countByLeague(league))
                .lastCoupon(getLastCoupon(user, CouponContext.PRIVATE_LEAGUE, league.getId()))
                .canCreate(false)
                .canJoin(false)
                .build();
    }

    private LeagueCardSummary buildPublicCard(User user) {
        Optional<League> leagueOpt = leagueMembershipService.getPublicLeague(user);
        boolean joined = leagueOpt.isPresent();

        if (!joined) {
            return LeagueCardSummary.builder()
                    .leagueType(LeagueType.PUBLIC)
                    .joined(false)
                    .canCreate(false)
                    .canJoin(true)
                    .build();
        }

        League league = leagueOpt.get();
        int balance = creditWalletRepository.findByUserAndLeague(user, league)
                .map(CreditWallet::getBalance)
                .orElse(CreditWalletService.INITIAL_BALANCE);
        return LeagueCardSummary.builder()
                .leagueType(LeagueType.PUBLIC)
                .leagueId(league.getId())
                .leagueName(league.getName())
                .joined(true)
                .rank(getRank(user, league))
                .creditBalance(balance)
                .memberCount((int) leagueMemberRepository.countByLeague(league))
                .lastCoupon(getLastCoupon(user, CouponContext.PUBLIC_LEAGUE, league.getId()))
                .canCreate(false)
                .canJoin(false)
                .build();
    }

    private Integer getRank(User user, League league) {
        return userScoreRepository
                .findGlobalAllTimeByUserId(user.getId(), league.getId())
                .map(UserScore::getRank)
                .orElse(null);
    }

    private LastCouponSummary getLastCoupon(User user, CouponContext context, Long leagueId) {
        Optional<Coupon> coupon = leagueId == null
                ? couponRepository.findFirstByUserAndContextAndLeagueIsNullOrderByCreatedAtDesc(user, context)
                : couponRepository.findFirstByUserAndContextAndLeague_IdOrderByCreatedAtDesc(user, context, leagueId);
        return coupon
                .map(c -> LastCouponSummary.builder()
                        .couponId(c.getId())
                        .stakeAmount(c.getStakeAmount())
                        .totalPoints(c.getTotalPoints())
                        .status(c.getStatus())
                        .selectionsCount(c.getSelectionsCount())
                        .createdAt(c.getCreatedAt())
                        .build())
                .orElse(null);
    }
}
