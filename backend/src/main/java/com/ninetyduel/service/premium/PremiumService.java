package com.ninetyduel.service.premium;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ninetyduel.dto.response.PremiumProductsResponse;
import com.ninetyduel.dto.response.PremiumStatusResponse;
import com.ninetyduel.entity.StoreNotification;
import com.ninetyduel.entity.Subscription;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.LeagueType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.StoreNotificationRepository;
import com.ninetyduel.repository.SubscriptionRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Premium membership: the single source of truth is the server, fed only with data read from
 * Apple / Google APIs (never with what the app claims). Notifications are treated as triggers:
 * the current state is always re-read from the store.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PremiumService {

    public static final String PREMIUM_REQUIRED = "PREMIUM_REQUIRED";
    static final Set<SubscriptionStatus> ENTITLED = EnumSet.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.GRACE_PERIOD);
    static final Set<SubscriptionStatus> OPEN = EnumSet.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.GRACE_PERIOD,
            SubscriptionStatus.BILLING_RETRY, SubscriptionStatus.PAUSED, SubscriptionStatus.PENDING);
    static final Duration RECONCILE_AHEAD = Duration.ofHours(6);

    private final SubscriptionRepository subscriptionRepository;
    private final StoreNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final LeagueMemberRepository leagueMemberRepository;
    private final com.ninetyduel.repository.LeagueRepository leagueRepository;
    private final AppleStoreClient appleClient;
    private final GoogleStoreClient googleClient;
    private final PremiumProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    // ------------------------------------------------------------------ entitlement

    @Transactional(readOnly = true)
    public boolean isPremium(User user) {
        return user.getId() != null && subscriptionRepository.existsEntitled(user, ENTITLED, Instant.now(clock));
    }

    @Transactional
    public UUID accountToken(User user) {
        if (user.getStoreAccountToken() == null) {
            User managed = userRepository.findById(user.getId()).orElseThrow();
            if (managed.getStoreAccountToken() == null) {
                managed.setStoreAccountToken(UUID.randomUUID());
                userRepository.save(managed);
            }
            user.setStoreAccountToken(managed.getStoreAccountToken());
        }
        return user.getStoreAccountToken();
    }

    @Transactional
    public PremiumStatusResponse status(User user) {
        Instant now = Instant.now(clock);
        List<Subscription> subscriptions = subscriptionRepository.findByUserOrderByExpiresAtDesc(user);
        Optional<Subscription> current = subscriptions.stream()
                .filter(s -> s.getReplacedBy() == null)
                .filter(s -> s.grantsAccessAt(now))
                .max(Comparator.comparing(Subscription::getExpiresAt))
                .or(() -> subscriptions.stream().filter(s -> s.getReplacedBy() == null).findFirst());
        boolean premium = current.map(s -> s.grantsAccessAt(now)).orElse(false);

        PremiumStatusResponse.PremiumStatusResponseBuilder builder = PremiumStatusResponse.builder()
                .premium(premium)
                .accountToken(accountToken(user).toString())
                .trialEligible(subscriptions.isEmpty())
                .privateLeagues(limit(user, LeagueType.PRIVATE, premium))
                .publicLeagues(limit(user, LeagueType.PUBLIC, premium));
        current.ifPresent(s -> builder
                .status(s.getStatus().name())
                .platform(s.getPlatform().name())
                .productId(s.getProductId())
                .plan(planOf(s.getProductId()))
                .expiresAt(s.getExpiresAt())
                .autoRenew(s.isAutoRenew())
                .inTrial(s.isInTrial() && s.grantsAccessAt(now))
                .billingIssue(s.getStatus() == SubscriptionStatus.GRACE_PERIOD
                        || s.getStatus() == SubscriptionStatus.BILLING_RETRY)
                .manageUrl(manageUrl(s)));
        return builder.build();
    }

    public PremiumProductsResponse products() {
        return new PremiumProductsResponse(properties.getApple().getProductIds(), properties.getGoogle().getProductIds());
    }

    // ------------------------------------------------------------------ league limits

    public static final String LEAGUE_LIMIT = "LEAGUE_LIMIT";

    /**
     * Throws if the user already reached the league limit for this type: PREMIUM_REQUIRED for free users,
     * LEAGUE_LIMIT for premium users (their caps are high: see premium.premium-limits).
     */
    @Transactional(readOnly = true)
    public void assertCanAddLeague(User user, LeagueType type) {
        if (type == LeagueType.GLOBAL) {
            return;
        }
        long used = leagueMemberRepository.countByUserAndLeague_LeagueTypeAndLeague_ActiveTrue(user, type);
        String kind = type == LeagueType.PRIVATE ? "özel" : "açık";
        if (isPremium(user)) {
            int limit = premiumLimit(type);
            if (used >= limit) {
                throw new ApiException("Premium ile en fazla " + limit + " " + kind + " ligde olabilirsin. "
                        + "Yeni bir lige katılmak için birinden ayrılabilirsin.",
                        HttpStatus.FORBIDDEN, LEAGUE_LIMIT);
            }
            return;
        }
        int limit = freeLimit(type);
        if (used >= limit) {
            throw new ApiException(
                    "Ücretsiz üyelikte en fazla " + limit + " " + kind + " lig oluşturabilir ya da katılabilirsin. "
                            + "Premium ile " + premiumLimit(type) + " lige kadar oluşturup katılabilirsin.",
                    HttpStatus.FORBIDDEN, PREMIUM_REQUIRED);
        }
    }

    /** Creating a public league: premium users may own at most premium.premium-limits.owned-public-leagues. */
    @Transactional(readOnly = true)
    public void assertCanCreatePublicLeague(User user) {
        if (!isPremium(user)) {
            return; // the free limit of one public league already applies
        }
        int limit = properties.getPremiumLimits().getOwnedPublicLeagues();
        long owned = leagueRepository.countByOwnerAndLeagueTypeAndActiveTrue(user, LeagueType.PUBLIC);
        if (owned >= limit) {
            throw new ApiException("En fazla " + limit + " açık lig kurabilirsin.", HttpStatus.FORBIDDEN, LEAGUE_LIMIT);
        }
    }

    private PremiumStatusResponse.LimitInfo limit(User user, LeagueType type, boolean premium) {
        int used = (int) leagueMemberRepository.countByUserAndLeague_LeagueTypeAndLeague_ActiveTrue(user, type);
        Integer limit = premium ? premiumLimit(type) : freeLimit(type);
        return PremiumStatusResponse.LimitInfo.builder()
                .used(used)
                .limit(limit)
                .canAdd(limit == null || used < limit)
                .build();
    }

    private int premiumLimit(LeagueType type) {
        return type == LeagueType.PRIVATE
                ? properties.getPremiumLimits().getPrivateLeagues()
                : properties.getPremiumLimits().getPublicLeagues();
    }

    private int freeLimit(LeagueType type) {
        return type == LeagueType.PRIVATE
                ? properties.getFreeLimits().getPrivateLeagues()
                : properties.getFreeLimits().getPublicLeagues();
    }

    // ------------------------------------------------------------------ purchases from the app

    @Transactional
    public PremiumStatusResponse verifyApple(User user, String transactionId) {
        StoreSubscriptionState state = load(() -> appleClient.fetch(transactionId));
        apply(state, user);
        return status(user);
    }

    @Transactional
    public PremiumStatusResponse verifyGoogle(User user, String productId, String purchaseToken) {
        StoreSubscriptionState state = load(() -> googleClient.fetch(purchaseToken));
        if (state.productId() != null && productId != null && !productId.equals(state.productId())) {
            throw new ApiException("Ürün bilgisi uyuşmuyor", HttpStatus.BAD_REQUEST);
        }
        apply(state, user);
        return status(user);
    }

    // ------------------------------------------------------------------ store notifications

    /** App Store Server Notifications v2 ({@code {"signedPayload": "..."}}). */
    @Transactional
    public void handleAppleNotification(String signedPayload) {
        AppleStoreClient.AppleNotification n;
        try {
            n = appleClient.decodeNotification(signedPayload);
        } catch (StoreVerificationException e) {
            throw new ApiException("Geçersiz bildirim", HttpStatus.BAD_REQUEST);
        }
        StoreNotification record = record(StorePlatform.APPLE, n.notificationId(), n.type(), n.originalTransactionId());
        if (record.isProcessed()) {
            return;
        }
        if (n.originalTransactionId() == null) { // TEST and similar
            markProcessed(record, null);
            return;
        }
        StoreSubscriptionState state = load(() -> appleClient.fetch(
                n.transactionId() != null ? n.transactionId() : n.originalTransactionId()));
        Subscription saved = apply(state, null);
        markProcessed(record, saved == null ? "unattributed: no account token and unknown subscription" : null);
    }

    /** Google Play Real-time developer notification (Pub/Sub push body). */
    @Transactional
    public void handleGoogleNotification(JsonNode pushBody) {
        JsonNode message = pushBody.path("message");
        String messageId = message.path("messageId").asText(message.path("message_id").asText(null));
        JsonNode data;
        try {
            data = objectMapper.readTree(new String(Base64.getDecoder().decode(message.path("data").asText("")),
                    StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new ApiException("Geçersiz bildirim", HttpStatus.BAD_REQUEST);
        }
        if (!properties.getGoogle().getPackageName().isBlank()
                && !properties.getGoogle().getPackageName().equals(data.path("packageName").asText())) {
            throw new ApiException("Bilinmeyen paket", HttpStatus.BAD_REQUEST);
        }

        String token = data.path("subscriptionNotification").path("purchaseToken").asText(null);
        String type = data.has("subscriptionNotification")
                ? "SUBSCRIPTION_" + data.path("subscriptionNotification").path("notificationType").asText()
                : data.has("voidedPurchaseNotification") ? "VOIDED" : data.has("testNotification") ? "TEST" : "OTHER";
        if (data.has("voidedPurchaseNotification")) {
            token = data.path("voidedPurchaseNotification").path("purchaseToken").asText(null);
        }
        StoreNotification record = record(StorePlatform.GOOGLE,
                messageId != null ? messageId : UUID.randomUUID().toString(), type, token);
        if (record.isProcessed()) {
            return;
        }
        if (token == null) {
            markProcessed(record, null);
            return;
        }
        if ("VOIDED".equals(type)) { // refund / chargeback: revoke immediately
            subscriptionRepository.findByPlatformAndStoreId(StorePlatform.GOOGLE, token).ifPresent(s -> {
                s.setStatus(SubscriptionStatus.REVOKED);
                s.setAutoRenew(false);
                s.setLastVerifiedAt(Instant.now(clock));
                subscriptionRepository.save(s);
            });
            markProcessed(record, null);
            return;
        }
        final String purchaseToken = token;
        StoreSubscriptionState state = load(() -> googleClient.fetch(purchaseToken));
        Subscription saved = apply(state, null);
        markProcessed(record, saved == null ? "unattributed: no account token and unknown subscription" : null);
    }

    // ------------------------------------------------------------------ reconciliation

    /** Re-reads subscriptions that are about to expire or in a payment problem (missed notifications). */
    public int reconcile() {
        Instant now = Instant.now(clock);
        List<Subscription> due = subscriptionRepository.findDueForReconciliation(
                OPEN, now.plus(RECONCILE_AHEAD), PageRequest.of(0, 100));
        int updated = 0;
        for (Subscription s : due) {
            try {
                StoreSubscriptionState state = s.getPlatform() == StorePlatform.APPLE
                        ? appleClient.fetch(s.getStoreId())
                        : googleClient.fetch(s.getStoreId());
                apply(state, null);
                updated++;
            } catch (StoreVerificationException e) {
                if (e.isNotFound()) {
                    s.setStatus(SubscriptionStatus.EXPIRED);
                    s.setLastVerifiedAt(now);
                    subscriptionRepository.save(s);
                }
                log.warn("Reconcile {} subscription {} failed: {}", s.getPlatform(), s.getId(), e.getMessage());
            } catch (Exception e) {
                log.warn("Reconcile {} subscription {} failed: {}", s.getPlatform(), s.getId(), e.getMessage());
            }
        }
        return updated;
    }

    // ------------------------------------------------------------------ core

    /**
     * Stores the store's state. {@code verifyingUser} is set when the app submits a purchase;
     * null for notifications/reconciliation (then the owner comes from the existing row or the account token).
     *
     * @return the saved subscription, or null when it cannot be attributed to a user
     */
    Subscription apply(StoreSubscriptionState state, User verifyingUser) {
        if (state.familyShared()) {
            // Family Sharing is off for our products; ignore it even if it gets switched on by mistake
            if (verifyingUser != null) {
                throw new ApiException("Aile paylaşımıyla gelen abonelikler desteklenmiyor. Premium için kendi "
                        + "hesabınla abone olmalısın.", HttpStatus.BAD_REQUEST, "FAMILY_SHARING_NOT_SUPPORTED");
            }
            log.warn("Ignoring family-shared Apple subscription {}", state.storeId());
            return null;
        }
        List<String> allowed = state.platform() == StorePlatform.APPLE
                ? properties.getApple().getProductIds()
                : properties.getGoogle().getProductIds();
        if (!allowed.isEmpty() && state.productId() != null && !allowed.contains(state.productId())) {
            throw new ApiException("Bilinmeyen ürün: " + state.productId(), HttpStatus.BAD_REQUEST);
        }

        Optional<Subscription> existing = subscriptionRepository.findByPlatformAndStoreId(state.platform(), state.storeId());
        User tokenOwner = ownerOfToken(state.accountToken());
        User owner;
        if (existing.isPresent()) {
            owner = existing.get().getUser();
            if (verifyingUser != null && !owner.getId().equals(verifyingUser.getId())) {
                throw new ApiException("Bu abonelik başka bir hesaba bağlı", HttpStatus.CONFLICT);
            }
        } else if (tokenOwner != null) {
            owner = tokenOwner;
            if (verifyingUser != null && !owner.getId().equals(verifyingUser.getId())) {
                throw new ApiException("Bu satın alma başka bir hesaba ait", HttpStatus.CONFLICT);
            }
        } else {
            owner = verifyingUser; // purchase without account token (e.g. older StoreKit): bind to the submitter
        }
        if (owner == null) {
            log.warn("{} subscription {} cannot be attributed to a user yet", state.platform(), state.productId());
            return null;
        }

        Instant now = Instant.now(clock);
        Subscription s = existing.orElseGet(() -> Subscription.builder()
                .user(owner)
                .platform(state.platform())
                .storeId(state.storeId())
                .build());
        s.setProductId(state.productId() != null ? state.productId() : s.getProductId());
        s.setStatus(state.status());
        s.setAutoRenew(state.autoRenew());
        s.setStartedAt(state.startedAt() != null ? state.startedAt() : s.getStartedAt());
        s.setExpiresAt(state.expiresAt());
        s.setEnvironment(state.environment());
        s.setInTrial(state.inTrial());
        s.setLastVerifiedAt(now);
        Subscription saved = subscriptionRepository.save(s);

        // Google upgrade/downgrade: the previous purchase token is superseded by this one
        if (state.replacesStoreId() != null) {
            subscriptionRepository.findByPlatformAndStoreId(state.platform(), state.replacesStoreId())
                    .filter(old -> !Objects.equals(old.getId(), saved.getId()))
                    .ifPresent(old -> {
                        old.setReplacedBy(saved);
                        old.setStatus(SubscriptionStatus.EXPIRED);
                        old.setAutoRenew(false);
                        old.setLastVerifiedAt(now);
                        subscriptionRepository.save(old);
                    });
        }
        if (state.needsAcknowledge() && state.status().grantsAccess()) {
            googleClient.acknowledge(state.productId(), state.storeId());
        }
        log.info("Subscription {} {} for user {}: {} until {}", state.platform(), state.productId(),
                owner.getId(), state.status(), state.expiresAt());
        return saved;
    }

    private User ownerOfToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return userRepository.findByStoreAccountToken(UUID.fromString(token)).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private StoreNotification record(StorePlatform platform, String id, String type, String storeId) {
        return notificationRepository.findByPlatformAndNotificationId(platform, id)
                .orElseGet(() -> notificationRepository.save(StoreNotification.builder()
                        .platform(platform)
                        .notificationId(id)
                        .type(type)
                        .storeId(storeId)
                        .processed(false)
                        .receivedAt(Instant.now(clock))
                        .build()));
    }

    private void markProcessed(StoreNotification record, String error) {
        record.setProcessed(true);
        record.setError(error);
        notificationRepository.save(record);
    }

    private StoreSubscriptionState load(java.util.function.Supplier<StoreSubscriptionState> fetch) {
        try {
            return fetch.get();
        } catch (StoreVerificationException e) {
            if (e.isNotFound()) {
                throw new ApiException("Satın alma mağazada bulunamadı", HttpStatus.BAD_REQUEST);
            }
            log.error("Store verification failed: {}", e.getMessage());
            throw new ApiException("Satın alma şu an doğrulanamadı, lütfen tekrar dene", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    static String planOf(String productId) {
        if (productId == null) {
            return null;
        }
        String p = productId.toLowerCase(Locale.ROOT);
        return p.contains("year") || p.contains("annual") || p.contains("yil") ? "YEARLY" : "MONTHLY";
    }

    private String manageUrl(Subscription s) {
        if (s.getPlatform() == StorePlatform.APPLE) {
            return "https://apps.apple.com/account/subscriptions";
        }
        return "https://play.google.com/store/account/subscriptions?package="
                + properties.getGoogle().getPackageName() + "&sku=" + s.getProductId();
    }
}
