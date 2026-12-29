package com.ninetyduel.service;

import com.ninetyduel.dto.request.LeagueInvitationBatchRequest;
import com.ninetyduel.dto.response.LeagueInvitationResponse;
import com.ninetyduel.entity.*;
import com.ninetyduel.enums.LeagueInvitationStatus;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeagueInvitationService {

    private static final int DEFAULT_EXPIRY_DAYS = 7;

    private final LeagueInvitationRepository leagueInvitationRepository;
    private final LeagueRepository leagueRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final UserRepository userRepository;
    private final FriendService friendService;
    private final LeagueMembershipService leagueMembershipService;
    private final PeriodScoreService periodScoreService;
    private final CreditWalletService creditWalletService;
    private final NotificationService notificationService;
    private final LeagueDepartureService leagueDepartureService;

    @Transactional
    public List<LeagueInvitationResponse> sendInvitations(
            User inviter, Long leagueId, LeagueInvitationBatchRequest request) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new ApiException("Lig bulunamadı", HttpStatus.NOT_FOUND));
        assertCanInvite(inviter, league);

        List<LeagueInvitationResponse> results = new ArrayList<>();
        for (Long invitedUserId : request.getInvitedUserIds()) {
            User invited = userRepository.findById(invitedUserId)
                    .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı: " + invitedUserId, HttpStatus.NOT_FOUND));
            results.add(sendSingleInvitation(inviter, league, invited));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public List<LeagueInvitationResponse> getIncomingInvitations(User user) {
        expireStaleInvitations(user);
        return leagueInvitationRepository
                .findByInvitedAndStatusOrderByCreatedAtDesc(user, LeagueInvitationStatus.PENDING)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public LeagueInvitationResponse acceptInvitation(User user, Long invitationId) {
        LeagueInvitation invitation = getPendingInvitationForInvitee(user, invitationId);
        if (invitation.isExpired()) {
            invitation.setStatus(LeagueInvitationStatus.EXPIRED);
            leagueInvitationRepository.save(invitation);
            throw new ApiException("Davet süresi dolmuş", HttpStatus.GONE);
        }

        League league = invitation.getLeague();
        if (league.getLeagueType() == LeagueType.PRIVATE) {
            leagueMembershipService.assertCanJoinPrivateLeague(user);
        } else if (league.getLeagueType() == LeagueType.PUBLIC) {
            leagueMembershipService.assertCanJoinPublicLeague(user);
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

        invitation.setStatus(LeagueInvitationStatus.ACCEPTED);
        invitation.setRespondedAt(Instant.now());
        leagueInvitationRepository.save(invitation);

        User inviter = invitation.getInviter();
        notificationService.notify(
                inviter,
                NotificationType.LEAGUE_INVITATION_ACCEPTED,
                user.getUsername() + " lig davetini kabul etti",
                user.getUsername() + " \"" + league.getName() + "\" ligine katıldı.",
                "{\"leagueId\":" + league.getId() + ",\"invitationId\":" + invitation.getId() + "}",
                invitation.getId());

        return toResponse(invitation);
    }

    @Transactional
    public void rejectInvitation(User user, Long invitationId) {
        LeagueInvitation invitation = getPendingInvitationForInvitee(user, invitationId);
        invitation.setStatus(LeagueInvitationStatus.REJECTED);
        invitation.setRespondedAt(Instant.now());
        leagueInvitationRepository.save(invitation);

        notificationService.notify(
                invitation.getInviter(),
                NotificationType.LEAGUE_INVITATION_REJECTED,
                user.getUsername() + " lig davetini reddetti",
                user.getUsername() + " \"" + invitation.getLeague().getName() + "\" davetini reddetti.",
                "{\"leagueId\":" + invitation.getLeague().getId() + ",\"invitationId\":" + invitation.getId() + "}",
                invitation.getId());
    }

    @Transactional
    public void cancelInvitation(User user, Long invitationId) {
        LeagueInvitation invitation = leagueInvitationRepository.findById(invitationId)
                .orElseThrow(() -> new ApiException("Davet bulunamadı", HttpStatus.NOT_FOUND));
        if (!invitation.getInviter().getId().equals(user.getId())) {
            throw new ApiException("Bu daveti iptal edemezsin", HttpStatus.FORBIDDEN);
        }
        if (invitation.getStatus() != LeagueInvitationStatus.PENDING) {
            throw new ApiException("Davet zaten işlenmiş", HttpStatus.CONFLICT);
        }
        invitation.setStatus(LeagueInvitationStatus.CANCELLED);
        invitation.setRespondedAt(Instant.now());
        leagueInvitationRepository.save(invitation);
    }

    @Transactional(readOnly = true)
    public long countIncomingPending(User user) {
        expireStaleInvitations(user);
        return leagueInvitationRepository.countByInvitedAndStatus(user, LeagueInvitationStatus.PENDING);
    }

    private LeagueInvitationResponse sendSingleInvitation(User inviter, League league, User invited) {
        if (inviter.getId().equals(invited.getId())) {
            throw new ApiException("Kendine davet gönderemezsin", HttpStatus.BAD_REQUEST);
        }
        if (!friendService.areFriends(inviter.getId(), invited.getId())) {
            throw new ApiException("Sadece arkadaşlarına davet gönderebilirsin", HttpStatus.FORBIDDEN);
        }
        if (leagueMemberRepository.existsByLeagueAndUser(league, invited)) {
            throw new ApiException(invited.getUsername() + " zaten lig üyesi", HttpStatus.CONFLICT);
        }
        if (leagueInvitationRepository.findPending(league.getId(), invited.getId()).isPresent()) {
            throw new ApiException(invited.getUsername() + " için bekleyen davet var", HttpStatus.CONFLICT);
        }
        if (leagueMemberRepository.countByLeague(league) >= league.getMaxMembers()) {
            throw new ApiException("Lig dolu (en fazla " + league.getMaxMembers() + " oyuncu)", HttpStatus.CONFLICT, "LEAGUE_FULL");
        }

        LeagueInvitation invitation = leagueInvitationRepository.save(LeagueInvitation.builder()
                .league(league)
                .inviter(inviter)
                .invited(invited)
                .status(LeagueInvitationStatus.PENDING)
                .expiresAt(Instant.now().plus(DEFAULT_EXPIRY_DAYS, ChronoUnit.DAYS))
                .build());

        notificationService.notify(
                invited,
                NotificationType.LEAGUE_INVITATION,
                inviter.getUsername() + " seni lige davet etti",
                "\"" + league.getName() + "\" ligine katılmak ister misin?",
                "{\"leagueId\":" + league.getId() + ",\"invitationId\":" + invitation.getId() + "}",
                invitation.getId());

        return toResponse(invitation);
    }

    private void assertCanInvite(User inviter, League league) {
        if (league.getLeagueType() != LeagueType.PRIVATE && league.getLeagueType() != LeagueType.PUBLIC) {
            throw new ApiException("Bu lig türüne davet gönderilemez", HttpStatus.BAD_REQUEST);
        }
        LeagueMember member = leagueMemberRepository.findByLeagueAndUser(league, inviter)
                .orElseThrow(() -> new ApiException("Lig üyesi değilsin", HttpStatus.FORBIDDEN));
        boolean isLeagueOwner = league.getOwner() != null && league.getOwner().getId().equals(inviter.getId());
        boolean isPrivileged = member.getRole() == LeagueMemberRole.OWNER
                || member.getRole() == LeagueMemberRole.ADMIN
                || isLeagueOwner;
        if (!isPrivileged) {
            throw new ApiException("Davet gönderme yetkin yok", HttpStatus.FORBIDDEN);
        }
    }

    private LeagueInvitation getPendingInvitationForInvitee(User user, Long invitationId) {
        LeagueInvitation invitation = leagueInvitationRepository.findById(invitationId)
                .orElseThrow(() -> new ApiException("Davet bulunamadı", HttpStatus.NOT_FOUND));
        if (!invitation.getInvited().getId().equals(user.getId())) {
            throw new ApiException("Bu daveti yanıtlayamazsın", HttpStatus.FORBIDDEN);
        }
        if (invitation.getStatus() != LeagueInvitationStatus.PENDING) {
            throw new ApiException("Davet zaten işlenmiş", HttpStatus.CONFLICT);
        }
        return invitation;
    }

    private void expireStaleInvitations(User user) {
        leagueInvitationRepository.findByInvitedAndStatusOrderByCreatedAtDesc(user, LeagueInvitationStatus.PENDING)
                .stream()
                .filter(LeagueInvitation::isExpired)
                .forEach(inv -> {
                    inv.setStatus(LeagueInvitationStatus.EXPIRED);
                    leagueInvitationRepository.save(inv);
                });
    }

    private LeagueInvitationResponse toResponse(LeagueInvitation invitation) {
        League league = invitation.getLeague();
        User inviter = invitation.getInviter();
        return LeagueInvitationResponse.builder()
                .id(invitation.getId())
                .leagueId(league.getId())
                .leagueName(league.getName())
                .leagueDescription(league.getDescription())
                .inviterId(inviter.getId())
                .inviterUsername(inviter.getUsername())
                .inviterDisplayName(inviter.getDisplayName())
                .status(invitation.getStatus().name())
                .expiresAt(invitation.getExpiresAt())
                .createdAt(invitation.getCreatedAt())
                .expired(invitation.isExpired())
                .build();
    }
}
