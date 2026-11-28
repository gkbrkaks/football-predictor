package com.footballpredictor.service.premium;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footballpredictor.dto.request.CreateLeagueRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.PremiumStatusResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.SubscriptionRepository;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.service.AuthService;
import com.footballpredictor.service.LeagueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {"football.sync.enabled=false",
        "premium.google.package-name=com.example.app",
        "premium.google.rtdn-token=secret"})
@ActiveProfiles("test")
@Transactional
class PremiumServiceIntegrationTest {

    @MockBean AppleStoreClient appleClient;
    @MockBean GoogleStoreClient googleClient;
    @Autowired PremiumService premiumService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired LeagueService leagueService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = register("alice");
        bob = register("bob");
    }

    @Test
    void freeUserCanHaveOnePrivateLeagueThenNeedsPremium() {
        leagueService.createLeague(alice, league("Ofis", LeagueType.PRIVATE));
        assertThatThrownBy(() -> leagueService.createLeague(alice, league("Aile", LeagueType.PRIVATE)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);

        // the public league limit is separate
        leagueService.createLeague(alice, league("Açık 1", LeagueType.PUBLIC));
        assertThatThrownBy(() -> leagueService.createLeague(alice, league("Açık 2", LeagueType.PUBLIC)))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PremiumService.PREMIUM_REQUIRED);
    }

    @Test
    void appleSubscriptionUnlocksUnlimitedLeaguesAndShowsInStatus() {
        UUID token = premiumService.accountToken(alice);
        when(appleClient.fetch("tx-1")).thenReturn(apple("orig-1", token.toString(), SubscriptionStatus.ACTIVE,
                Instant.now().plus(30, ChronoUnit.DAYS)));

        PremiumStatusResponse status = premiumService.verifyApple(alice, "tx-1");

        assertThat(status.isPremium()).isTrue();
        assertThat(status.isTrialEligible()).isFalse(); // has subscribed once: no more trials
        assertThat(status.getPlatform()).isEqualTo("APPLE");
        assertThat(status.getPlan()).isEqualTo("MONTHLY");
        assertThat(status.getPrivateLeagues().getLimit()).isNull();
        leagueService.createLeague(alice, league("Ofis", LeagueType.PRIVATE));
        leagueService.createLeague(alice, league("Aile", LeagueType.PRIVATE));
        leagueService.createLeague(alice, league("Okul", LeagueType.PRIVATE));
        assertThat(premiumService.status(alice).getPrivateLeagues().getUsed()).isEqualTo(3);
    }

    @Test
    void newUserIsTrialEligibleAndTrialIsReported() {
        assertThat(premiumService.status(alice).isTrialEligible()).isTrue();
        UUID token = premiumService.accountToken(alice);
        when(appleClient.fetch("tx-t")).thenReturn(StoreSubscriptionState.builder()
                .platform(StorePlatform.APPLE).storeId("orig-t").productId("premium.yearly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true).inTrial(true)
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS)).accountToken(token.toString()).build());

        PremiumStatusResponse s = premiumService.verifyApple(alice, "tx-t");
        assertThat(s.isPremium()).isTrue();          // full premium during the trial
        assertThat(s.isInTrial()).isTrue();
        assertThat(s.getPlan()).isEqualTo("YEARLY");
    }

    @Test
    void familySharedPurchaseDoesNotGrantPremium() {
        when(appleClient.fetch("tx-f")).thenReturn(StoreSubscriptionState.builder()
                .platform(StorePlatform.APPLE).storeId("orig-f").productId("premium.monthly")
                .status(SubscriptionStatus.ACTIVE).expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .familyShared(true).build());
        assertThatThrownBy(() -> premiumService.verifyApple(alice, "tx-f"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("FAMILY_SHARING_NOT_SUPPORTED");
        assertThat(premiumService.isPremium(alice)).isFalse();
    }

    @Test
    void receiptOfAnotherAccountIsRejected() {
        UUID aliceToken = premiumService.accountToken(alice);
        when(appleClient.fetch("tx-a")).thenReturn(apple("orig-a", aliceToken.toString(), SubscriptionStatus.ACTIVE,
                Instant.now().plus(30, ChronoUnit.DAYS)));

        assertThatThrownBy(() -> premiumService.verifyApple(bob, "tx-a"))
                .isInstanceOf(ApiException.class).hasMessageContaining("başka bir hesaba");
        assertThat(premiumService.isPremium(bob)).isFalse();

        // the owner can still verify it
        premiumService.verifyApple(alice, "tx-a");
        assertThat(premiumService.isPremium(alice)).isTrue();
        // and once bound, nobody else can claim it even without a token
        when(appleClient.fetch("tx-a2")).thenReturn(apple("orig-a", null, SubscriptionStatus.ACTIVE,
                Instant.now().plus(30, ChronoUnit.DAYS)));
        assertThatThrownBy(() -> premiumService.verifyApple(bob, "tx-a2")).isInstanceOf(ApiException.class);
    }

    @Test
    void expiredOrBillingRetryDoesNotGrantAccess() {
        UUID token = premiumService.accountToken(alice);
        when(appleClient.fetch("tx-e")).thenReturn(apple("orig-e", token.toString(), SubscriptionStatus.ACTIVE,
                Instant.now().minus(1, ChronoUnit.MINUTES)));
        assertThat(premiumService.verifyApple(alice, "tx-e").isPremium()).isFalse();

        when(appleClient.fetch("tx-e")).thenReturn(apple("orig-e", token.toString(), SubscriptionStatus.BILLING_RETRY,
                Instant.now().plus(5, ChronoUnit.DAYS)));
        PremiumStatusResponse s = premiumService.verifyApple(alice, "tx-e");
        assertThat(s.isPremium()).isFalse();
        assertThat(s.isBillingIssue()).isTrue();
    }

    @Test
    void googlePurchaseIsAcknowledgedAndRtdnRefundRevokes() throws Exception {
        UUID token = premiumService.accountToken(alice);
        when(googleClient.fetch("ptoken")).thenReturn(StoreSubscriptionState.builder()
                .platform(StorePlatform.GOOGLE).storeId("ptoken").productId("premium_yearly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true)
                .expiresAt(Instant.now().plus(365, ChronoUnit.DAYS))
                .accountToken(token.toString()).needsAcknowledge(true).build());

        PremiumStatusResponse status = premiumService.verifyGoogle(alice, "premium_yearly", "ptoken");
        assertThat(status.isPremium()).isTrue();
        assertThat(status.getPlan()).isEqualTo("YEARLY");
        verify(googleClient, times(1)).acknowledge("premium_yearly", "ptoken");

        String voided = Base64.getEncoder().encodeToString("""
                {"packageName":"com.example.app","voidedPurchaseNotification":{"purchaseToken":"ptoken"}}
                """.getBytes(StandardCharsets.UTF_8));
        var body = new ObjectMapper().readTree("{\"message\":{\"messageId\":\"m1\",\"data\":\"" + voided + "\"}}");
        premiumService.handleGoogleNotification(body);
        assertThat(premiumService.isPremium(alice)).isFalse();

        // the same message again is ignored (idempotent)
        premiumService.handleGoogleNotification(body);
    }

    @Test
    void googleRenewalNotificationUpdatesExpiry() throws Exception {
        UUID token = premiumService.accountToken(alice);
        Instant renewed = Instant.now().plus(60, ChronoUnit.DAYS);
        when(googleClient.fetch(anyString())).thenReturn(StoreSubscriptionState.builder()
                .platform(StorePlatform.GOOGLE).storeId("tok2").productId("premium_monthly")
                .status(SubscriptionStatus.ACTIVE).autoRenew(true).expiresAt(renewed)
                .accountToken(token.toString()).build());
        String data = Base64.getEncoder().encodeToString("""
                {"packageName":"com.example.app","subscriptionNotification":{"notificationType":2,"purchaseToken":"tok2","subscriptionId":"premium_monthly"}}
                """.getBytes(StandardCharsets.UTF_8));
        premiumService.handleGoogleNotification(new ObjectMapper()
                .readTree("{\"message\":{\"messageId\":\"m2\",\"data\":\"" + data + "\"}}"));

        // attributed through the account token even though the app never called verify
        assertThat(premiumService.status(alice).getExpiresAt()).isEqualTo(renewed);
        assertThat(subscriptionRepository.findByPlatformAndStoreId(StorePlatform.GOOGLE, "tok2")).isPresent();
    }

    private StoreSubscriptionState apple(String originalId, String accountToken, SubscriptionStatus status, Instant expires) {
        return StoreSubscriptionState.builder()
                .platform(StorePlatform.APPLE).storeId(originalId).productId("premium.monthly")
                .status(status).autoRenew(true).expiresAt(expires).environment("SANDBOX")
                .accountToken(accountToken).build();
    }

    private User register(String name) {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(name + suffix);
        req.setEmail(name + suffix + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail(name + suffix + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest league(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
