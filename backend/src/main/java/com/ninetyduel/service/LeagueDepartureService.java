package com.ninetyduel.service;

import com.ninetyduel.entity.League;
import com.ninetyduel.entity.LeagueDeparture;
import com.ninetyduel.entity.LeagueMember;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueDepartureReason;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.LeagueDepartureRepository;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.LeagueRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.premium.LeagueAccessService;
import com.ninetyduel.service.premium.PremiumProperties;
import com.ninetyduel.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Leaving a league and removing members. The user's credits, coupons and scores in the league are kept
 * (they only drop out of the ranking while not a member), so rejoining continues where they left off.
 * <ul>
 *   <li>The global league cannot be left; the owner cannot leave their own league.</li>
 *   <li>Free plan: after leaving, no new league of that type for {@code leave-join-cooldown-days}
 *       (the league they left can be rejoined).</li>
 *   <li>A removed user cannot join that league again and gets no cooldown.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class LeagueDepartureService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.of("Europe/Istanbul"));

    private final LeagueRepository leagueRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final LeagueDepartureRepository departureRepository;
    private final UserRepository userRepository;
    private final LeagueAccessService leagueAccessService;
    private final PremiumService premiumService;
    private final PremiumProperties properties;
    private final NotificationService notificationService;
    private final Clock clock;

    @Transactional
    public void leave(User user, Long leagueId) {
        League league = getLeague(leagueId);
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            throw new ApiException("Global ligden ayrılamazsın", HttpStatus.BAD_REQUEST);
        }
        LeagueMember membership = leagueMemberRepository.findByLeagueAndUser(league, user)
                .orElseThrow(() -> new ApiException("Bu ligin üyesi değilsin", HttpStatus.BAD_REQUEST));
        if (membership.getRole() == LeagueMemberRole.OWNER) {
            throw new ApiException("Lig kurucusu ligden ayrılamaz", HttpStatus.BAD_REQUEST);
        }
        leagueAccessService.onLeave(user, league);
        leagueMemberRepository.delete(membership);
        record(league, user, LeagueDepartureReason.LEFT);
    }

    @Transactional
    public void removeMember(User owner, Long leagueId, Long userId) {
        League league = getLeague(leagueId);
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            throw new ApiException("Global ligden üye çıkarılamaz", HttpStatus.BAD_REQUEST);
        }
        boolean isOwner = leagueMemberRepository.findByLeagueAndUser(league, owner)
                .map(m -> m.getRole() == LeagueMemberRole.OWNER)
                .orElse(false);
        if (!isOwner) {
            throw new ApiException("Sadece lig kurucusu üye çıkarabilir", HttpStatus.FORBIDDEN);
        }
        if (owner.getId().equals(userId)) {
            throw new ApiException("Kendini ligden çıkaramazsın", HttpStatus.BAD_REQUEST);
        }
        User member = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        LeagueMember membership = leagueMemberRepository.findByLeagueAndUser(league, member)
                .orElseThrow(() -> new ApiException("Bu kullanıcı ligin üyesi değil", HttpStatus.BAD_REQUEST));
        leagueAccessService.onLeave(member, league);
        leagueMemberRepository.delete(membership);
        record(league, member, LeagueDepartureReason.REMOVED);
        notificationService.notify(member, NotificationType.LEAGUE_INVITE,
                "Ligden çıkarıldın",
                "\"" + league.getName() + "\" liginden çıkarıldın.",
                "{\"leagueId\":" + league.getId() + "}");
    }

    /** Before joining or accepting an invitation: removed users and the free plan's leave cooldown. */
    @Transactional(readOnly = true)
    public void assertCanEnter(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            return;
        }
        if (departureRepository.existsByLeagueAndUserAndReason(league, user, LeagueDepartureReason.REMOVED)) {
            throw new ApiException("Bu ligden çıkarıldığın için tekrar katılamazsın", HttpStatus.FORBIDDEN);
        }
        // the league they left themselves can be rejoined at any time
        if (departureRepository.existsByLeagueAndUserAndReason(league, user, LeagueDepartureReason.LEFT)) {
            return;
        }
        assertNoCooldown(user, league.getLeagueType());
    }

    /** Before creating a league of {@code type}. */
    @Transactional(readOnly = true)
    public void assertNoCooldown(User user, LeagueType type) {
        Instant until = cooldownUntil(user, type).orElse(null);
        if (until != null) {
            throw new ApiException("Ligden ayrıldığın için yeni bir lige " + DATE.format(until)
                    + " tarihinden sonra katılabilirsin. Premium ile beklemeden katılabilirsin.",
                    HttpStatus.FORBIDDEN, PremiumService.PREMIUM_REQUIRED);
        }
    }

    /** End of the free plan's join cooldown for {@code type}, if one is running. */
    @Transactional(readOnly = true)
    public Optional<Instant> cooldownUntil(User user, LeagueType type) {
        if (type == LeagueType.GLOBAL || premiumService.isPremium(user)) {
            return Optional.empty();
        }
        Duration cooldown = Duration.ofDays(properties.getLeaveJoinCooldownDays());
        Instant now = Instant.now(clock);
        return departureRepository.findByUserAndLeagueTypeAndReasonAndCreatedAtAfterOrderByCreatedAtDesc(
                        user, type, LeagueDepartureReason.LEFT, now.minus(cooldown))
                .stream().findFirst()
                .map(d -> d.getCreatedAt().plus(cooldown));
    }

    @Transactional(readOnly = true)
    public boolean isRemoved(User user, League league) {
        return departureRepository.existsByLeagueAndUserAndReason(league, user, LeagueDepartureReason.REMOVED);
    }

    private void record(League league, User user, LeagueDepartureReason reason) {
        departureRepository.save(LeagueDeparture.builder()
                .league(league)
                .user(user)
                .leagueType(league.getLeagueType())
                .reason(reason)
                .build());
    }

    private League getLeague(Long leagueId) {
        return leagueRepository.findById(leagueId)
                .orElseThrow(() -> new ApiException("Lig bulunamadı", HttpStatus.NOT_FOUND));
    }
}
