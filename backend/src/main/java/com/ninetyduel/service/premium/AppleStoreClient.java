package com.ninetyduel.service.premium;

import com.apple.itunes.storekit.client.APIException;
import com.apple.itunes.storekit.client.AppStoreServerAPIClient;
import com.apple.itunes.storekit.model.AutoRenewStatus;
import com.apple.itunes.storekit.model.Environment;
import com.apple.itunes.storekit.model.JWSRenewalInfoDecodedPayload;
import com.apple.itunes.storekit.model.JWSTransactionDecodedPayload;
import com.apple.itunes.storekit.model.InAppOwnershipType;
import com.apple.itunes.storekit.model.LastTransactionsItem;
import com.apple.itunes.storekit.model.OfferDiscountType;
import com.apple.itunes.storekit.model.OfferType;
import com.apple.itunes.storekit.model.ResponseBodyV2DecodedPayload;
import com.apple.itunes.storekit.model.Status;
import com.apple.itunes.storekit.model.StatusResponse;
import com.apple.itunes.storekit.model.SubscriptionGroupIdentifierItem;
import com.apple.itunes.storekit.verification.SignedDataVerifier;
import com.apple.itunes.storekit.verification.VerificationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * App Store Server API + signed data verification (Apple's official library).
 * Every state change is read from Apple's API; signed payloads are verified against Apple's root CAs.
 */
@Component
@Slf4j
public class AppleStoreClient {

    public record AppleNotification(String notificationId, String type, String subtype,
                                    String originalTransactionId, String transactionId) {}

    private final PremiumProperties.Apple config;
    private final Map<Environment, AppStoreServerAPIClient> clients = new EnumMap<>(Environment.class);
    private final Map<Environment, SignedDataVerifier> verifiers = new EnumMap<>(Environment.class);
    private final List<Environment> environments;

    public AppleStoreClient(PremiumProperties properties) {
        this.config = properties.getApple();
        this.environments = switch (config.getEnvironment().toUpperCase()) {
            case "PRODUCTION" -> List.of(Environment.PRODUCTION);
            case "SANDBOX" -> List.of(Environment.SANDBOX);
            default -> List.of(Environment.PRODUCTION, Environment.SANDBOX);
        };
        if (isConfigured()) {
            try {
                String key = privateKey();
                List<byte[]> roots = rootCertificates();
                for (Environment env : environments) {
                    clients.put(env, new AppStoreServerAPIClient(
                            key, config.getKeyId(), config.getIssuerId(), config.getBundleId(), env));
                    verifiers.put(env, new SignedDataVerifier(
                            streams(roots), config.getBundleId(), config.getAppAppleId(), env, true));
                }
                log.info("Apple App Store verification ready (bundle={}, environments={})",
                        config.getBundleId(), environments);
            } catch (Exception e) {
                log.error("Apple App Store verification could not be initialised: {}", e.getMessage());
                clients.clear();
                verifiers.clear();
            }
        } else {
            log.warn("Apple App Store verification not configured (premium.apple.*)");
        }
    }

    public boolean isConfigured() {
        return !config.getBundleId().isBlank() && !config.getIssuerId().isBlank() && !config.getKeyId().isBlank()
                && (!config.getPrivateKey().isBlank() || !config.getPrivateKeyPath().isBlank())
                && !config.getRootCertificatesDir().isBlank();
    }

    public boolean isReady() {
        return !clients.isEmpty();
    }

    /** Current state of the subscription that {@code transactionId} belongs to (any transaction of it). */
    public StoreSubscriptionState fetch(String transactionId) {
        ensureReady();
        StoreVerificationException last = null;
        for (Environment env : environments) {
            try {
                return fetch(env, transactionId);
            } catch (APIException e) {
                boolean notFound = e.getHttpStatusCode() == 404;
                // Production answers 401 (not 404) for an app that is not on the App Store yet, so a
                // TestFlight / sandbox purchase must still be looked up in the next environment.
                boolean tryNext = notFound || e.getHttpStatusCode() == 401;
                last = new StoreVerificationException("App Store (" + env + "): " + e.getMessage(), notFound, e);
                if (!tryNext) {
                    throw last;
                }
            } catch (IOException e) {
                throw new StoreVerificationException("App Store'a ulaşılamadı", false, e);
            } catch (VerificationException e) {
                throw new StoreVerificationException("App Store verisi doğrulanamadı: " + e.getStatus(), false, e);
            }
        }
        throw last != null ? last : new StoreVerificationException("İşlem bulunamadı", true, null);
    }

    private StoreSubscriptionState fetch(Environment env, String transactionId)
            throws APIException, IOException, VerificationException {
        AppStoreServerAPIClient client = clients.get(env);
        SignedDataVerifier verifier = verifiers.get(env);

        JWSTransactionDecodedPayload purchased = verifier.verifyAndDecodeTransaction(
                client.getTransactionInfo(transactionId).getSignedTransactionInfo());
        String originalId = purchased.getOriginalTransactionId();

        StatusResponse statuses = client.getAllSubscriptionStatuses(transactionId, null);
        LastTransactionsItem item = findItem(statuses, originalId);
        if (item == null) {
            throw new StoreVerificationException("Abonelik durumu bulunamadı", true, null);
        }
        JWSTransactionDecodedPayload latest = verifier.verifyAndDecodeTransaction(item.getSignedTransactionInfo());
        JWSRenewalInfoDecodedPayload renewal = item.getSignedRenewalInfo() != null
                ? verifier.verifyAndDecodeRenewalInfo(item.getSignedRenewalInfo())
                : null;
        return toState(item.getStatus(), latest, renewal, env);
    }

    static StoreSubscriptionState toState(Status appleStatus, JWSTransactionDecodedPayload tx,
                                          JWSRenewalInfoDecodedPayload renewal, Environment env) {
        SubscriptionStatus status = switch (appleStatus == null ? Status.EXPIRED : appleStatus) {
            case ACTIVE -> SubscriptionStatus.ACTIVE;
            case BILLING_GRACE_PERIOD -> SubscriptionStatus.GRACE_PERIOD;
            case BILLING_RETRY -> SubscriptionStatus.BILLING_RETRY;
            case REVOKED -> SubscriptionStatus.REVOKED;
            case EXPIRED -> SubscriptionStatus.EXPIRED;
        };
        if (tx.getRevocationDate() != null) {
            status = SubscriptionStatus.REVOKED;
        }
        Instant expires = tx.getExpiresDate() != null ? Instant.ofEpochMilli(tx.getExpiresDate()) : null;
        if (status == SubscriptionStatus.GRACE_PERIOD && renewal != null && renewal.getGracePeriodExpiresDate() != null) {
            Instant grace = Instant.ofEpochMilli(renewal.getGracePeriodExpiresDate());
            if (expires == null || grace.isAfter(expires)) {
                expires = grace;
            }
        }
        return StoreSubscriptionState.builder()
                .platform(StorePlatform.APPLE)
                .storeId(tx.getOriginalTransactionId())
                .productId(tx.getProductId())
                .status(status)
                .autoRenew(renewal != null && renewal.getAutoRenewStatus() == AutoRenewStatus.ON)
                .startedAt(tx.getOriginalPurchaseDate() != null ? Instant.ofEpochMilli(tx.getOriginalPurchaseDate()) : null)
                .expiresAt(expires)
                .environment(env.name())
                .accountToken(tx.getAppAccountToken() != null ? tx.getAppAccountToken().toString() : null)
                .familyShared(tx.getInAppOwnershipType() == InAppOwnershipType.FAMILY_SHARED)
                .inTrial(tx.getOfferType() == OfferType.INTRODUCTORY_OFFER
                        && tx.getOfferDiscountType() == OfferDiscountType.FREE_TRIAL)
                .build();
    }

    /** Verifies an App Store Server Notification v2 and returns what it is about. */
    public AppleNotification decodeNotification(String signedPayload) {
        ensureReady();
        VerificationException last = null;
        for (Environment env : environments) {
            try {
                SignedDataVerifier verifier = verifiers.get(env);
                ResponseBodyV2DecodedPayload payload = verifier.verifyAndDecodeNotification(signedPayload);
                String originalId = null;
                String txId = null;
                if (payload.getData() != null && payload.getData().getSignedTransactionInfo() != null) {
                    JWSTransactionDecodedPayload tx =
                            verifier.verifyAndDecodeTransaction(payload.getData().getSignedTransactionInfo());
                    originalId = tx.getOriginalTransactionId();
                    txId = tx.getTransactionId();
                }
                return new AppleNotification(payload.getNotificationUUID(),
                        payload.getNotificationType() != null ? payload.getNotificationType().name() : null,
                        payload.getSubtype() != null ? payload.getSubtype().name() : null,
                        originalId, txId);
            } catch (VerificationException e) {
                last = e; // wrong environment for this verifier: try the next one
            }
        }
        throw new StoreVerificationException("Apple bildirimi doğrulanamadı", false, last);
    }

    private static LastTransactionsItem findItem(StatusResponse statuses, String originalTransactionId) {
        if (statuses == null || statuses.getData() == null) {
            return null;
        }
        for (SubscriptionGroupIdentifierItem group : statuses.getData()) {
            if (group.getLastTransactions() == null) {
                continue;
            }
            for (LastTransactionsItem item : group.getLastTransactions()) {
                if (originalTransactionId.equals(item.getOriginalTransactionId())) {
                    return item;
                }
            }
        }
        return null;
    }

    private void ensureReady() {
        if (!isReady()) {
            throw new StoreVerificationException("App Store doğrulaması yapılandırılmamış", false, null);
        }
    }

    private String privateKey() throws IOException {
        return !config.getPrivateKey().isBlank()
                ? config.getPrivateKey().replace("\\n", "\n")
                : Files.readString(Path.of(config.getPrivateKeyPath()));
    }

    private List<byte[]> rootCertificates() throws IOException {
        List<byte[]> certs = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of(config.getRootCertificatesDir()))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".cer")).toList()) {
                certs.add(Files.readAllBytes(file));
            }
        }
        if (certs.isEmpty()) {
            throw new IOException("no .cer files in " + config.getRootCertificatesDir());
        }
        return certs;
    }

    private static Set<InputStream> streams(List<byte[]> certs) {
        Set<InputStream> set = new HashSet<>();
        certs.forEach(c -> set.add(new ByteArrayInputStream(c)));
        return set;
    }
}
