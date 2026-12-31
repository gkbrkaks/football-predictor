package com.ninetyduel.service.premium;

import com.ninetyduel.dto.request.CreateLeagueRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.response.LeagueResponse;
import com.ninetyduel.entity.Subscription;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.SubscriptionRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.AuthService;
import com.ninetyduel.service.LeagueService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {"football.sync.enabled=false", "premium.premium-limits.private-leagues=3",
        "premium.premium-limits.owned-public-leagues=3"})
@ActiveProfiles("test")
@Transactional
class PremiumLeagueCapsIntegrationTest {

    @MockBean AppleStoreClient appleClient;
    @MockBean GoogleStoreClient googleClient;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired LeagueService leagueService;
    @Autowired PremiumService premiumService;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;

    @Test
    void premiumHasHighButFiniteCaps() {
        User user = premium(register("cap"));
        for (int i = 0; i < 3; i++) {
            leagueService.createLeague(user, league("Özel " + i, LeagueType.PRIVATE));
        }
        assertThatThrownBy(() -> leagueService.createLeague(user, league("Fazla", LeagueType.PRIVATE)))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.LEAGUE_LIMIT);
        assertThat(premiumService.status(user).getPrivateLeagues().getLimit()).isEqualTo(3);

        // at most 3 owned public leagues
        for (int i = 0; i < 3; i++) {
            leagueService.createLeague(user, league("Açık " + i, LeagueType.PUBLIC));
        }
        assertThatThrownBy(() -> leagueService.createLeague(user, league("Açık 4", LeagueType.PUBLIC)))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.LEAGUE_LIMIT);
    }

    @Test
    void freeUsersStillGetThePremiumOffer() {
        User user = register("fre");
        leagueService.createLeague(user, league("Tek", LeagueType.PRIVATE));
        assertThatThrownBy(() -> leagueService.createLeague(user, league("İki", LeagueType.PRIVATE)))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);
    }

    @Test
    void oldPublicLeaguesNobodyJoinedAreHiddenFromThePublicList() {
        User owner = register("own");
        User viewer = register("vie");
        LeagueResponse fresh = leagueService.createLeague(owner, league("Yeni açık", LeagueType.PUBLIC));
        assertThat(leagueService.getPublicLeagues(viewer)).extracting(LeagueResponse::getId).contains(fresh.getId());

        entityManager.flush();
        jdbc.update("update leagues set created_at = ? where id = ?",
                Timestamp.from(Instant.now().minus(31, ChronoUnit.DAYS)), fresh.getId());
        entityManager.clear();
        assertThat(leagueService.getPublicLeagues(viewer)).extracting(LeagueResponse::getId)
                .doesNotContain(fresh.getId());
    }

    private User premium(User user) {
        subscriptionRepository.save(Subscription.builder()
                .user(user).platform(StorePlatform.APPLE).storeId("orig-" + UUID.randomUUID()).productId("premium.monthly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true)
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS)).lastVerifiedAt(Instant.now())
                .build());
        return user;
    }

    private User register(String prefix) {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(prefix + suffix);
        req.setEmail(prefix + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail(prefix + suffix + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest league(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
