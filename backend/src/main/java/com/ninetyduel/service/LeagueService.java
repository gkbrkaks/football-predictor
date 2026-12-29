package com.ninetyduel.service;

import com.ninetyduel.dto.request.CreateLeagueRequest;
import com.ninetyduel.dto.request.JoinLeagueRequest;
import com.ninetyduel.dto.response.LeagueMemberResponse;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeagueService {

    private static final String INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final LeagueRepository leagueRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final SeasonRepository seasonRepository;
    private final UserScoreRepository userScoreRepository;
    private final PeriodScoreService periodScoreService;
    private final GamificationService gamificationService;
    private final NotificationService notificationService;
    private final LeagueMembershipService leagueMembershipService;
    private final CreditWalletService creditWalletService;
    private final com.ninetyduel.service.premium.LeagueAccessService leagueAccessService;
    private final LeagueDepartureService leagueDepartureService;
    private final com.ninetyduel.service.premium.PremiumService premiumService;
    private final com.ninetyduel.service.premium.PremiumProperties premiumProperties;
    private final com.ninetyduel.service.premium.PremiumBadgeService premiumBadgeService;

    /** Free plan over the limit: make this league the active one (see LeagueAccessService). */
    @Transactional
    public LeagueResponse activateLeague(User user, Long leagueId) {
        League league = getLeagueOrThrow(leagueId);
        leagueAccessService.activate(user, league);
        return toResponse(league, user);
    }

    @Transactional(readOnly = true)
    public List<LeagueResponse> getMyLeagues(User user) {
        return leagueMemberRepository.findByUser(user).stream()
                .map(m -> toResponse(m.getLeague(), user))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeagueResponse> getPublicLeagues(User user) {
        // leagues nobody else joined within N days are left out, so the list stays useful
        java.time.Instant lonelyBefore = java.time.Instant.now()
                .minus(java.time.Duration.ofDays(premiumProperties.getHideLonelyPublicLeaguesAfterDays()));
        return leagueRepository.findByLeagueTypeAndActiveTrue(LeagueType.PUBLIC).stream()
                .filter(league -> !leagueMemberRepository.existsByLeagueAndUser(league, user))
                .filter(league -> league.getCreatedAt() == null || league.getCreatedAt().isAfter(lonelyBefore)
                        || leagueMemberRepository.countByLeague(league) > 1)
                .map(league -> toResponse(league, user))
                .toList();
    }

    @Transactional(readOnly = true)
    public LeagueResponse getLeague(Long leagueId, User user) {
        League league = getLeagueOrThrow(leagueId);
        assertCanView(league, user);
        return toResponse(league, user);
    }

    @Transactional(readOnly = true)
    public List<LeagueMemberResponse> getMembers(Long leagueId, User user) {
        League league = getLeagueOrThrow(leagueId);
        assertCanView(league, user);

        List<LeagueMemberResponse> members = leagueMemberRepository.findByLeague(league).stream()
                .map(member -> {
                    int points = userScoreRepository
                            .findGlobalAllTimeByUserId(member.getUser().getId(), league.getId())
                            .map(UserScore::getTotalPoints)
                            .orElse(0);
                    Integer rank = userScoreRepository
                            .findGlobalAllTimeByUserId(member.getUser().getId(), league.getId())
                            .map(userScoreRepository::liveRank)
                            .orElse(null);
                    return LeagueMemberResponse.builder()
                            .userId(member.getUser().getId())
                            .username(member.getUser().getUsername())
                            .role(member.getRole())
                            .totalPoints(points)
                            .rank(rank)
                            .joinedAt(member.getJoinedAt())
                            .build();
                })
                .toList();
        premiumBadgeService.mark(members, LeagueMemberResponse::getUserId, LeagueMemberResponse::setPremium);
        return members;
    }

    @Transactional
    public LeagueResponse createLeague(User user, CreateLeagueRequest request) {
        if (request.getLeagueType() == LeagueType.GLOBAL) {
            throw new ApiException("Global lig oluşturulamaz", HttpStatus.BAD_REQUEST);
        }
        if (request.getLeagueType() == LeagueType.PRIVATE) {
            leagueMembershipService.assertCanCreatePrivateLeague(user);
        } else if (request.getLeagueType() == LeagueType.PUBLIC) {
            leagueMembershipService.assertCanCreatePublicLeague(user);
        }
        leagueDepartureService.assertNoCooldown(user, request.getLeagueType());

        Season season = seasonRepository.findFirstByActiveTrueOrderByStartDateDesc()
                .orElseThrow(() -> new ApiException("Aktif sezon bulunamadı", HttpStatus.INTERNAL_SERVER_ERROR));

        League league = League.builder()
                .name(request.getName())
                .description(request.getDescription())
                .season(season.getName())
                .seasonRef(season)
                .leagueType(request.getLeagueType())
                .owner(user)
                .inviteCode(generateInviteCode())
                .active(true)
                .maxMembers(League.MAX_MEMBERS)
                .build();

        league = leagueRepository.save(league);

        leagueMemberRepository.save(LeagueMember.builder()
                .league(league)
                .user(user)
                .role(LeagueMemberRole.OWNER)
                .build());

        periodScoreService.ensureLeagueScores(user, league);
        creditWalletService.ensureLeagueWallet(user, league);
        gamificationService.onLeagueCreated(user);

        return toResponse(league, user);
    }

    @Transactional
    public LeagueResponse createPrivateLeague(User user, CreateLeagueRequest request) {
        request.setLeagueType(LeagueType.PRIVATE);
        return createLeague(user, request);
    }

    @Transactional
    public LeagueResponse joinPrivateLeague(User user, JoinLeagueRequest request) {
        leagueMembershipService.assertCanJoinPrivateLeague(user);
        League league = leagueRepository.findByInviteCode(request.getInviteCode().toUpperCase())
                .orElseThrow(() -> new ApiException("Geçersiz davet kodu", HttpStatus.NOT_FOUND));
        if (league.getLeagueType() != LeagueType.PRIVATE) {
            throw new ApiException("Bu davet kodu özel lige ait değil", HttpStatus.BAD_REQUEST);
        }
        return addMember(user, league);
    }

    @Transactional(readOnly = true)
    public LeagueResponse getMyPrivateLeague(User user) {
        League league = leagueMembershipService.getPrivateLeague(user)
                .orElseThrow(() -> new ApiException("Özel lig bulunamadı", HttpStatus.NOT_FOUND));
        return toResponse(league, user);
    }

    @Transactional
    public LeagueResponse joinLeague(User user, JoinLeagueRequest request) {
        leagueMembershipService.assertCanJoinPrivateLeague(user);
        League league = leagueRepository.findByInviteCode(request.getInviteCode().toUpperCase())
                .orElseThrow(() -> new ApiException("Geçersiz davet kodu", HttpStatus.NOT_FOUND));
        if (league.getLeagueType() != LeagueType.PRIVATE) {
            throw new ApiException("Özel lig için davet kodu kullan", HttpStatus.BAD_REQUEST);
        }
        return addMember(user, league);
    }

    @Transactional
    public LeagueResponse joinPublicLeague(User user, Long leagueId) {
        leagueMembershipService.assertCanJoinPublicLeague(user);
        League league = getLeagueOrThrow(leagueId);
        if (league.getLeagueType() != LeagueType.PUBLIC) {
            throw new ApiException("Bu lig herkese açık değil. Davet kodu kullan.", HttpStatus.BAD_REQUEST);
        }
        return addMember(user, league);
    }

    private LeagueResponse addMember(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            throw new ApiException("Global lige bu şekilde katılınamaz", HttpStatus.BAD_REQUEST);
        }

        if (leagueMemberRepository.existsByLeagueAndUser(league, user)) {
            throw new ApiException("Zaten bu ligin üyesisin", HttpStatus.CONFLICT);
        }
        leagueDepartureService.assertCanEnter(user, league);

        leagueRepository.lockById(league.getId());
        long memberCount = leagueMemberRepository.countByLeague(league);
        if (memberCount >= league.getMaxMembers()) {
            throw new ApiException("Lig dolu (en fazla " + league.getMaxMembers() + " oyuncu)", HttpStatus.CONFLICT, "LEAGUE_FULL");
        }

        leagueMemberRepository.save(LeagueMember.builder()
                .league(league)
                .user(user)
                .role(LeagueMemberRole.MEMBER)
                .build());

        periodScoreService.ensureLeagueScores(user, league);
        creditWalletService.ensureLeagueWallet(user, league);

        if (league.getOwner() != null && !league.getOwner().getId().equals(user.getId())) {
            notificationService.notify(league.getOwner(), NotificationType.LEAGUE_INVITE,
                    user.getUsername() + " lige katıldı",
                    user.getUsername() + " \"" + league.getName() + "\" ligine katıldı.",
                    "{\"leagueId\":" + league.getId() + ",\"userId\":" + user.getId() + "}");
        }

        return toResponse(league, user);
    }

    private League getLeagueOrThrow(Long leagueId) {
        return leagueRepository.findById(leagueId)
                .orElseThrow(() -> new ApiException("Lig bulunamadı", HttpStatus.NOT_FOUND));
    }

    private void assertCanView(League league, User user) {
        if (leagueMemberRepository.existsByLeagueAndUser(league, user)) {
            return;
        }
        if (league.getLeagueType() == LeagueType.PUBLIC || league.getLeagueType() == LeagueType.GLOBAL) {
            return;
        }
        throw new ApiException("Bu lige erişim yetkin yok", HttpStatus.FORBIDDEN);
    }

    private LeagueResponse toResponse(League league, User user) {
        LeagueMemberRole myRole = leagueMemberRepository.findByLeagueAndUser(league, user)
                .map(LeagueMember::getRole)
                .orElse(null);

        boolean canSeeInviteCode = myRole == LeagueMemberRole.OWNER || myRole == LeagueMemberRole.ADMIN;

        return LeagueResponse.builder()
                .id(league.getId())
                .name(league.getName())
                .description(league.getDescription())
                .season(league.getSeason())
                .leagueType(league.getLeagueType())
                .inviteCode(canSeeInviteCode ? league.getInviteCode() : null)
                .memberCount((int) leagueMemberRepository.countByLeague(league))
                .maxMembers(league.getMaxMembers())
                .myRole(myRole)
                .ownerId(league.getOwner() != null ? league.getOwner().getId() : null)
                .ownerUsername(league.getOwner() != null ? league.getOwner().getUsername() : null)
                .createdAt(league.getCreatedAt())
                .readOnly(myRole != null && leagueAccessService.isReadOnly(user, league))
                .canLeave(league.getLeagueType() != LeagueType.GLOBAL
                        && myRole != null && myRole != LeagueMemberRole.OWNER)
                .leaveCooldownDays(league.getLeagueType() != LeagueType.GLOBAL && myRole != null
                        && !premiumService.isPremium(user) ? premiumProperties.getLeaveJoinCooldownDays() : null)
                .leaveVacatesActive(myRole != null && leagueAccessService.leavingVacatesActive(user, league))
                .activeChangeDays(premiumProperties.getActiveLeagueChangeDays())
                .removedFromLeague(myRole == null && league.getLeagueType() != LeagueType.GLOBAL
                        && leagueDepartureService.isRemoved(user, league))
                .build();
    }

    private String generateInviteCode() {
        SecureRandom random = new SecureRandom();
        StringBuilder code = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            code.append(INVITE_CHARS.charAt(random.nextInt(INVITE_CHARS.length())));
        }
        String candidate = code.toString();
        if (leagueRepository.findByInviteCode(candidate).isPresent()) {
            return generateInviteCode();
        }
        return candidate;
    }
}
