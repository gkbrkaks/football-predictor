package com.ninetyduel.service.premium;

import com.ninetyduel.entity.ActiveLeagueChange;
import com.ninetyduel.entity.League;
import com.ninetyduel.entity.LeagueMember;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.ActiveLeagueChangeRepository;
import com.ninetyduel.repository.LeagueMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Read-only leagues after premium ends: a free user keeps {@code free-limits} leagues per type
 * active (the one they picked, otherwise the oldest membership); the rest stay visible but accept
 * no new coupons. The active league can be changed at most every {@code active-league-change-days}.
 */
@Service
@RequiredArgsConstructor
public class LeagueAccessService {

    public static final String LEAGUE_READ_ONLY = "LEAGUE_READ_ONLY";
    public static final String ACTIVE_CHANGE_COOLDOWN = "ACTIVE_LEAGUE_CHANGE_COOLDOWN";

    private final PremiumService premiumService;
    private final PremiumProperties properties;
    private final LeagueMemberRepository leagueMemberRepository;
    private final ActiveLeagueChangeRepository changeRepository;
    private final Clock clock;

    /** Adds read-only counts and change cooldowns to a premium status response. */
    @Transactional(readOnly = true)
    public com.ninetyduel.dto.response.PremiumStatusResponse enrich(
            User user, com.ninetyduel.dto.response.PremiumStatusResponse status) {
        status.getPrivateLeagues().setReadOnly(readOnlyCount(user, LeagueType.PRIVATE));
        status.getPrivateLeagues().setActiveChangeAvailableAt(activeChangeAvailableAt(user, LeagueType.PRIVATE));
        status.getPublicLeagues().setReadOnly(readOnlyCount(user, LeagueType.PUBLIC));
        status.getPublicLeagues().setActiveChangeAvailableAt(activeChangeAvailableAt(user, LeagueType.PUBLIC));
        return status;
    }

    /** Leagues of the type in which the user can still play. All of them for premium users. */
    @Transactional(readOnly = true)
    public Set<Long> activeLeagueIds(User user, LeagueType type) {
        List<LeagueMember> memberships = memberships(user, type);
        if (type == LeagueType.GLOBAL || premiumService.isPremium(user)) {
            return ids(memberships);
        }
        if (vacatedUntil(user, type) != null) {
            return Set.of(); // left the active league: everything of this type waits for the cooldown
        }
        int limit = limit(type);
        return ids(memberships.stream()
                .sorted(Comparator.comparing(LeagueMember::isPreferredActive).reversed()
                        .thenComparing(LeagueMember::getJoinedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(LeagueMember::getId))
                .limit(limit)
                .toList());
    }

    @Transactional(readOnly = true)
    public boolean isReadOnly(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL || user.getId() == null || user.getId() < 0) {
            return false;
        }
        if (!leagueMemberRepository.existsByLeagueAndUser(league, user)) {
            return false; // not a member: nothing to play anyway
        }
        return !activeLeagueIds(user, league.getLeagueType()).contains(league.getId());
    }

    /** Called before accepting a coupon in a private/public league. */
    @Transactional(readOnly = true)
    public void assertCanPlay(User user, League league) {
        if (isReadOnly(user, league)) {
            throw new ApiException(
                    "Premium üyeliğin sona erdiği için bu lig salt okunur. Sıralamayı görebilirsin ama yeni kupon "
                            + "yapamazsın. Aktif ligini değiştirebilir ya da Premium'a geçebilirsin.",
                    HttpStatus.FORBIDDEN, LEAGUE_READ_ONLY);
        }
    }

    /** When the user may change the active league again (null = now). */
    @Transactional(readOnly = true)
    public Instant activeChangeAvailableAt(User user, LeagueType type) {
        return changeRepository.findByUserAndLeagueType(user, type)
                .map(c -> c.getChangedAt().plus(cooldown()))
                .filter(at -> at.isAfter(Instant.now(clock)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public int readOnlyCount(User user, LeagueType type) {
        if (type == LeagueType.GLOBAL) {
            return 0;
        }
        int total = memberships(user, type).size();
        return Math.max(0, total - activeLeagueIds(user, type).size());
    }

    /** Makes {@code league} the user's active league of its type (free plan only, cooldown applies). */
    @Transactional
    public void activate(User user, League league) {
        LeagueType type = league.getLeagueType();
        if (type == LeagueType.GLOBAL) {
            throw new ApiException("Global lig her zaman aktiftir", HttpStatus.BAD_REQUEST);
        }
        LeagueMember membership = leagueMemberRepository.findByLeagueAndUser(league, user)
                .orElseThrow(() -> new ApiException("Bu ligin üyesi değilsin", HttpStatus.FORBIDDEN));
        if (!isReadOnly(user, league)) {
            return; // already active (or premium): nothing to change
        }
        Instant availableAt = activeChangeAvailableAt(user, type);
        if (availableAt != null) {
            String date = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                    .withZone(ZoneId.of("Europe/Istanbul")).format(availableAt);
            throw new ApiException("Aktif ligini en fazla " + cooldown().toDays() + " günde bir değiştirebilirsin. "
                    + "Bir sonraki değişiklik: " + date, HttpStatus.CONFLICT, ACTIVE_CHANGE_COOLDOWN);
        }
        for (LeagueMember m : memberships(user, type)) {
            boolean chosen = m.getId().equals(membership.getId());
            if (m.isPreferredActive() != chosen) {
                m.setPreferredActive(chosen);
                leagueMemberRepository.save(m);
            }
        }
        ActiveLeagueChange change = changeRepository.findByUserAndLeagueType(user, type)
                .orElseGet(() -> ActiveLeagueChange.builder().user(user).leagueType(type).build());
        change.setChangedAt(Instant.now(clock));
        change.setVacated(false);
        changeRepository.save(change);
    }

    /**
     * True if leaving {@code league} would switch the user's active league without the change cooldown:
     * a free user above the limit (premium ended) leaving the league they currently play in.
     */
    @Transactional(readOnly = true)
    public boolean leavingVacatesActive(User user, League league) {
        LeagueType type = league.getLeagueType();
        if (type == LeagueType.GLOBAL || premiumService.isPremium(user)) {
            return false;
        }
        return memberships(user, type).size() > limit(type)
                && activeLeagueIds(user, type).contains(league.getId());
    }

    /** Called before the membership is deleted: starts the change cooldown with no active league. */
    @Transactional
    public void onLeave(User user, League league) {
        if (!leavingVacatesActive(user, league)) {
            return;
        }
        LeagueType type = league.getLeagueType();
        ActiveLeagueChange change = changeRepository.findByUserAndLeagueType(user, type)
                .orElseGet(() -> ActiveLeagueChange.builder().user(user).leagueType(type).build());
        change.setChangedAt(Instant.now(clock));
        change.setVacated(true);
        changeRepository.save(change);
    }

    /** End of the no-active-league period after leaving the active league, or null. */
    private Instant vacatedUntil(User user, LeagueType type) {
        return changeRepository.findByUserAndLeagueType(user, type)
                .filter(ActiveLeagueChange::isVacated)
                .map(c -> c.getChangedAt().plus(cooldown()))
                .filter(at -> at.isAfter(Instant.now(clock)))
                .orElse(null);
    }

    private List<LeagueMember> memberships(User user, LeagueType type) {
        return leagueMemberRepository.findByUserAndLeague_LeagueTypeOrderByJoinedAtAsc(user, type).stream()
                .filter(m -> m.getLeague().isActive())
                .toList();
    }

    private int limit(LeagueType type) {
        return type == LeagueType.PRIVATE
                ? properties.getFreeLimits().getPrivateLeagues()
                : properties.getFreeLimits().getPublicLeagues();
    }

    private Duration cooldown() {
        return Duration.ofDays(properties.getActiveLeagueChangeDays());
    }

    private static Set<Long> ids(List<LeagueMember> memberships) {
        Set<Long> ids = new LinkedHashSet<>();
        memberships.forEach(m -> ids.add(m.getLeague().getId()));
        return ids;
    }
}
