package com.ninetyduel.service;

import com.ninetyduel.dto.response.HomeSummaryResponse;
import com.ninetyduel.dto.response.LastCouponSummary;
import com.ninetyduel.dto.response.LeagueCardSummary;
import com.ninetyduel.dto.response.PremiumStatusResponse;
import com.ninetyduel.entity.LeagueMember;
import java.util.List;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.CouponContext;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.PeriodType;
import com.ninetyduel.repository.*;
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
    private final com.ninetyduel.service.premium.PremiumService premiumService;
    private final com.ninetyduel.service.premium.LeagueAccessService leagueAccessService;

    @Transactional
    public HomeSummaryResponse getSummary(User user) {
        PremiumStatusResponse premium = premiumService.status(user);
        List<LeagueCardSummary> privateLeagues = cards(user, LeagueType.PRIVATE);
        List<LeagueCardSummary> publicLeagues = cards(user, LeagueType.PUBLIC);
        boolean canAddPrivate = premium.getPrivateLeagues().isCanAdd();
        boolean canAddPublic = premium.getPublicLeagues().isCanAdd();
        return HomeSummaryResponse.builder()
                .global(buildGlobalCard(user))
                .privateLeague(privateLeagues.isEmpty()
                        ? emptyCard(LeagueType.PRIVATE, canAddPrivate, canAddPrivate)
                        : privateLeagues.get(0))
                .publicLeague(publicLeagues.isEmpty()
                        ? emptyCard(LeagueType.PUBLIC, canAddPublic, canAddPublic)
                        : publicLeagues.get(0))
                .privateLeagues(privateLeagues)
                .publicLeagues(publicLeagues)
                .premium(premium.isPremium())
                .canAddPrivate(canAddPrivate)
                .canAddPublic(canAddPublic)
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

    /** Every active league of the type the user is in, oldest membership first. */
    private List<LeagueCardSummary> cards(User user, LeagueType type) {
        CouponContext context = type == LeagueType.PRIVATE ? CouponContext.PRIVATE_LEAGUE : CouponContext.PUBLIC_LEAGUE;
        java.util.Set<Long> active = leagueAccessService.activeLeagueIds(user, type);
        return leagueMemberRepository.findByUserAndLeague_LeagueTypeOrderByJoinedAtAsc(user, type).stream()
                .map(LeagueMember::getLeague)
                .filter(League::isActive)
                .map(league -> LeagueCardSummary.builder()
                        .leagueType(type)
                        .leagueId(league.getId())
                        .leagueName(league.getName())
                        .joined(true)
                        .rank(getRank(user, league))
                        .creditBalance(creditWalletRepository.findByUserAndLeague(user, league)
                                .map(CreditWallet::getBalance)
                                .orElse(CreditWalletService.INITIAL_BALANCE))
                        .memberCount((int) leagueMemberRepository.countByLeague(league))
                        .lastCoupon(getLastCoupon(user, context, league.getId()))
                        .canCreate(false)
                        .canJoin(false)
                        .readOnly(!active.contains(league.getId()))
                        .build())
                .toList();
    }

    private static LeagueCardSummary emptyCard(LeagueType type, boolean canCreate, boolean canJoin) {
        return LeagueCardSummary.builder()
                .leagueType(type)
                .joined(false)
                .canCreate(canCreate)
                .canJoin(canJoin)
                .build();
    }

    private Integer getRank(User user, League league) {
        return userScoreRepository
                .findGlobalAllTimeByUserId(user.getId(), league.getId())
                .map(userScoreRepository::liveRank)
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
