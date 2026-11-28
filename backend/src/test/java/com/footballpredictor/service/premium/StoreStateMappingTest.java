package com.footballpredictor.service.premium;

import com.apple.itunes.storekit.model.AutoRenewStatus;
import com.apple.itunes.storekit.model.Environment;
import com.apple.itunes.storekit.model.JWSRenewalInfoDecodedPayload;
import com.apple.itunes.storekit.model.JWSTransactionDecodedPayload;
import com.apple.itunes.storekit.model.Status;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StoreStateMappingTest {

    @Test
    void appleActiveWithAccountToken() {
        UUID token = UUID.randomUUID();
        JWSTransactionDecodedPayload tx = new JWSTransactionDecodedPayload()
                .originalTransactionId("1000").productId("premium.monthly")
                .expiresDate(Instant.parse("2026-12-28T10:00:00Z").toEpochMilli())
                .originalPurchaseDate(Instant.parse("2026-11-28T10:00:00Z").toEpochMilli())
                .appAccountToken(token);
        JWSRenewalInfoDecodedPayload renewal = new JWSRenewalInfoDecodedPayload().autoRenewStatus(AutoRenewStatus.ON);

        StoreSubscriptionState s = AppleStoreClient.toState(Status.ACTIVE, tx, renewal, Environment.SANDBOX);

        assertThat(s.status()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(s.storeId()).isEqualTo("1000");
        assertThat(s.autoRenew()).isTrue();
        assertThat(s.accountToken()).isEqualTo(token.toString());
        assertThat(s.expiresAt()).isEqualTo(Instant.parse("2026-12-28T10:00:00Z"));
        assertThat(s.environment()).isEqualTo("SANDBOX");
    }

    @Test
    void appleGracePeriodExtendsAccessAndRefundRevokes() {
        JWSTransactionDecodedPayload tx = new JWSTransactionDecodedPayload()
                .originalTransactionId("1").productId("p").expiresDate(1_000L);
        JWSRenewalInfoDecodedPayload renewal = new JWSRenewalInfoDecodedPayload()
                .autoRenewStatus(AutoRenewStatus.ON).gracePeriodExpiresDate(5_000L);
        StoreSubscriptionState grace = AppleStoreClient.toState(Status.BILLING_GRACE_PERIOD, tx, renewal, Environment.PRODUCTION);
        assertThat(grace.status()).isEqualTo(SubscriptionStatus.GRACE_PERIOD);
        assertThat(grace.expiresAt()).isEqualTo(Instant.ofEpochMilli(5_000L));

        tx.setRevocationDate(2_000L);
        assertThat(AppleStoreClient.toState(Status.ACTIVE, tx, null, Environment.PRODUCTION).status())
                .isEqualTo(SubscriptionStatus.REVOKED);
    }

    @Test
    void googleStates() throws Exception {
        ObjectMapper m = new ObjectMapper();
        String json = """
                {"subscriptionState": "SUBSCRIPTION_STATE_CANCELED",
                 "startTime": "2026-11-01T00:00:00Z",
                 "acknowledgementState": "ACKNOWLEDGEMENT_STATE_PENDING",
                 "linkedPurchaseToken": "old-token",
                 "externalAccountIdentifiers": {"obfuscatedExternalAccountId": "acc-1"},
                 "testPurchase": {},
                 "lineItems": [{"productId": "premium_yearly", "expiryTime": "2027-11-01T00:00:00Z",
                                "autoRenewingPlan": {"autoRenewEnabled": false}}]}
                """;
        StoreSubscriptionState s = GoogleStoreClient.toState("tok", m.readTree(json));
        // canceled = auto renew off but still paid until expiry
        assertThat(s.status()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(s.autoRenew()).isFalse();
        assertThat(s.productId()).isEqualTo("premium_yearly");
        assertThat(s.expiresAt()).isEqualTo(Instant.parse("2027-11-01T00:00:00Z"));
        assertThat(s.replacesStoreId()).isEqualTo("old-token");
        assertThat(s.needsAcknowledge()).isTrue();
        assertThat(s.accountToken()).isEqualTo("acc-1");
        assertThat(s.environment()).isEqualTo("SANDBOX");

        assertThat(GoogleStoreClient.toState("t", m.readTree("{\"subscriptionState\":\"SUBSCRIPTION_STATE_ON_HOLD\"}")).status())
                .isEqualTo(SubscriptionStatus.BILLING_RETRY);
        assertThat(GoogleStoreClient.toState("t", m.readTree("{\"subscriptionState\":\"SUBSCRIPTION_STATE_IN_GRACE_PERIOD\"}")).status())
                .isEqualTo(SubscriptionStatus.GRACE_PERIOD);
        assertThat(GoogleStoreClient.toState("t", m.readTree("{\"subscriptionState\":\"SUBSCRIPTION_STATE_EXPIRED\"}")).status())
                .isEqualTo(SubscriptionStatus.EXPIRED);
    }

    @Test
    void freeTrialIsDetectedOnBothStores() throws Exception {
        JWSTransactionDecodedPayload trial = new JWSTransactionDecodedPayload()
                .originalTransactionId("t").productId("premium.yearly").expiresDate(1L)
                .offerType(com.apple.itunes.storekit.model.OfferType.INTRODUCTORY_OFFER)
                .offerDiscountType(com.apple.itunes.storekit.model.OfferDiscountType.FREE_TRIAL);
        assertThat(AppleStoreClient.toState(Status.ACTIVE, trial, null, Environment.SANDBOX).inTrial()).isTrue();
        trial.setOfferDiscountType(com.apple.itunes.storekit.model.OfferDiscountType.PAY_UP_FRONT);
        assertThat(AppleStoreClient.toState(Status.ACTIVE, trial, null, Environment.SANDBOX).inTrial()).isFalse();

        ObjectMapper m = new ObjectMapper();
        assertThat(GoogleStoreClient.isFreeTrial(m.readTree("{\"offerPhase\":{\"freeTrial\":{}}}"))).isTrue();
        assertThat(GoogleStoreClient.isFreeTrial(m.readTree("{\"offerDetails\":{\"offerId\":\"yearly-trial-7d\"}}"))).isTrue();
        assertThat(GoogleStoreClient.isFreeTrial(m.readTree("{\"offerPhase\":{\"basePrice\":{}}}"))).isFalse();
    }

    @Test
    void planFromProductId() {
        assertThat(PremiumService.planOf("premium.yearly")).isEqualTo("YEARLY");
        assertThat(PremiumService.planOf("premium_monthly")).isEqualTo("MONTHLY");
    }
}
