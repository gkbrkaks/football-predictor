package com.ninetyduel.service;

import com.ninetyduel.entity.League;
import com.ninetyduel.entity.LeagueMember;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.LeagueRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Permanent, immediate account deletion (App Store guideline 5.1.1(v), Google Play data deletion).
 * Personal data is deleted; the user row is kept but anonymised ("Silinmiş kullanıcı #id") so that
 * other players' past rankings stay intact. Leagues the user owns go to their oldest other member,
 * or are closed when nobody else is left. Store subscriptions are NOT cancelled by this (only the
 * user can do that in the App Store / Google Play) — the app warns about it before deleting.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountDeletionService {

    /** Rows that belong only to the user (child tables first: H2 test schemas have no ON DELETE CASCADE). */
    private static final List<String> PERSONAL_DATA = List.of(
            "DELETE FROM coupon_selections WHERE coupon_id IN (SELECT id FROM coupons WHERE user_id = ?)",
            "DELETE FROM coupons WHERE user_id = ?",
            "DELETE FROM credit_transactions WHERE user_id = ?",
            "DELETE FROM credit_bonus_grants WHERE wallet_id IN (SELECT id FROM credit_wallets WHERE user_id = ?)",
            "DELETE FROM credit_wallets WHERE user_id = ?",
            "DELETE FROM predictions WHERE user_id = ?",
            "DELETE FROM notifications WHERE user_id = ?",
            "DELETE FROM user_badges WHERE user_id = ?",
            "DELETE FROM user_achievements WHERE user_id = ?",
            "DELETE FROM user_stats WHERE user_id = ?",
            "DELETE FROM weekly_bonus_claims WHERE user_id = ?",
            "DELETE FROM subscriptions WHERE user_id = ?",
            "DELETE FROM active_league_changes WHERE user_id = ?",
            "DELETE FROM password_reset_codes WHERE user_id = ?",
            "DELETE FROM device_tokens WHERE user_id = ?",
            "DELETE FROM support_messages WHERE user_id = ?",
            "DELETE FROM league_members WHERE user_id = ?"
    );
    /** Rows shared with another user (two user columns). */
    private static final List<String> RELATIONS = List.of(
            "DELETE FROM friend_requests WHERE sender_id = ? OR receiver_id = ?",
            "DELETE FROM friend_links WHERE user_low_id = ? OR user_high_id = ?",
            "DELETE FROM friendships WHERE requester_id = ? OR addressee_id = ?",
            "DELETE FROM blocked_users WHERE blocker_id = ? OR blocked_id = ?",
            "DELETE FROM league_invitations WHERE inviter_id = ? OR invited_id = ?",
            "DELETE FROM user_reports WHERE reporter_id = ? OR reported_id = ?",
            "DELETE FROM user_follows WHERE follower_id = ? OR followed_id = ?"
    );

    private final UserRepository userRepository;
    private final LeagueRepository leagueRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Transactional
    public void deleteAccount(User user, String password) {
        if (user.getDeletedAt() != null) {
            throw new ApiException("Hesap zaten silinmiş", HttpStatus.GONE);
        }
        if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException("Şifre hatalı", HttpStatus.FORBIDDEN, "WRONG_PASSWORD");
        }
        Long id = user.getId();

        transferOwnedLeagues(user);
        leagueRepository.flush(); // JPA changes must reach the DB before the plain SQL below

        for (String sql : PERSONAL_DATA) {
            jdbc.update(sql, id);
        }
        for (String sql : RELATIONS) {
            jdbc.update(sql, id, id);
        }

        User managed = userRepository.findById(id).orElseThrow();
        managed.setUsername("Silinmiş kullanıcı #" + id);
        managed.setEmail("deleted+" + id + "@deleted.invalid");
        managed.setPasswordHash("!deleted"); // not a valid BCrypt hash: no password can ever match
        managed.setDisplayName(null);
        managed.setAvatarUrl(null);
        managed.setPublicUserCode("DEL-" + id);
        managed.setSearchableByCode(false);
        managed.setStoreAccountToken(null);
        managed.setDeletedAt(Instant.now(clock));
        userRepository.save(managed);
        log.info("Account {} deleted", id);
    }

    @Transactional
    public void acceptDisclaimer(User user) {
        User managed = userRepository.findById(user.getId()).orElseThrow();
        if (managed.getDisclaimerAcceptedAt() == null) {
            managed.setDisclaimerAcceptedAt(Instant.now(clock));
            userRepository.save(managed);
        }
    }

    /** Hands each owned league to its oldest other member; closes leagues nobody else is in. */
    private void transferOwnedLeagues(User user) {
        for (League league : leagueRepository.findByOwner(user)) {
            Optional<LeagueMember> successor = leagueMemberRepository.findByLeague(league).stream()
                    .filter(m -> !m.getUser().getId().equals(user.getId()))
                    .min(Comparator.comparing(LeagueMember::getJoinedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(LeagueMember::getId));
            if (successor.isPresent()) {
                LeagueMember next = successor.get();
                next.setRole(LeagueMemberRole.OWNER);
                leagueMemberRepository.save(next);
                league.setOwner(next.getUser());
                notificationService.notify(next.getUser(), NotificationType.LEAGUE_OWNERSHIP,
                        "Lig sahipliği sana devredildi",
                        "\"" + league.getName() + "\" liginin yeni sahibi sensin.",
                        "{\"leagueId\":" + league.getId() + "}");
            } else {
                league.setOwner(null);
                league.setActive(false);
            }
            leagueRepository.save(league);
        }
    }
}
