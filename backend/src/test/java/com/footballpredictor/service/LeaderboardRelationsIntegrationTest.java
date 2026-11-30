package com.footballpredictor.service;

import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.request.SendFriendRequestRequest;
import com.footballpredictor.dto.response.LeaderboardEntryResponse;
import com.footballpredictor.entity.FriendLink;
import com.footballpredictor.entity.User;
import com.footballpredictor.repository.FriendLinkRepository;
import com.footballpredictor.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class LeaderboardRelationsIntegrationTest {

    @Autowired AuthService authService;
    @Autowired FriendService friendService;
    @Autowired BlockService blockService;
    @Autowired AccountDeletionService accountDeletionService;
    @Autowired UserRepository userRepository;
    @Autowired FriendLinkRepository friendLinkRepository;

    @Test
    void eachRowKnowsItsRelationToTheViewer() {
        User me = register("me");
        User friend = register("fr");
        User outgoing = register("out");
        User incoming = register("in");
        User stranger = register("st");
        User blocked = register("bl");
        User deleted = register("del");

        long[] pair = FriendLink.canonicalPair(me.getId(), friend.getId());
        friendLinkRepository.save(FriendLink.builder().userLowId(pair[0]).userHighId(pair[1]).build());
        friendService.sendRequest(me, to(outgoing));
        var incomingRequest = friendService.sendRequest(incoming, to(me));
        blockService.blockUser(me, blocked.getId());
        accountDeletionService.deleteAccount(deleted, "secret123");

        List<LeaderboardEntryResponse> rows = new ArrayList<>();
        for (User u : List.of(me, friend, outgoing, incoming, stranger, blocked, deleted)) {
            rows.add(LeaderboardEntryResponse.builder().userId(u.getId()).username(u.getUsername()).build());
        }
        friendService.markRelations(me, rows);

        assertThat(rows).extracting(LeaderboardEntryResponse::getRelation)
                .containsExactly("SELF", "FRIEND", "OUTGOING", "INCOMING", "NONE", "UNAVAILABLE", "UNAVAILABLE");
        assertThat(rows.get(3).getFriendRequestId()).isEqualTo(incomingRequest.getId());
        assertThat(rows.get(4).getFriendRequestId()).isNull();
    }

    @Autowired LeaderboardService leaderboardService;
    @Autowired LeagueService leagueService;

    @Test
    void privateLeagueRankingIsForMembersOnly() {
        User owner = register("own");
        User outsider = register("out");
        var request = new com.footballpredictor.dto.request.CreateLeagueRequest();
        request.setName("Gizli");
        request.setLeagueType(com.footballpredictor.enums.LeagueType.PRIVATE);
        Long leagueId = leagueService.createLeague(owner, request).getId();

        leaderboardService.assertCanView(owner, leagueId);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> leaderboardService.assertCanView(outsider, leagueId))
                .isInstanceOf(com.footballpredictor.exception.ApiException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> leaderboardService.assertCanView(null, leagueId))
                .isInstanceOf(com.footballpredictor.exception.ApiException.class);
        leaderboardService.assertCanView(outsider, null); // global: everyone
    }

    private static SendFriendRequestRequest to(User u) {
        SendFriendRequestRequest r = new SendFriendRequestRequest();
        r.setUserId(u.getId());
        return r;
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }
}
