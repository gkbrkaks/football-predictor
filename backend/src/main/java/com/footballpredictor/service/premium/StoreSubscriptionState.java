package com.footballpredictor.service.premium;

import lombok.Builder;

import java.time.Instant;

/**
 * Authoritative state of one subscription as reported by a store, normalized.
 *
 * @param storeId       Apple originalTransactionId / Google purchaseToken
 * @param accountToken  the account token we passed at purchase time (appAccountToken /
 *                      obfuscatedExternalAccountId), null if the store has none
 * @param replacesStoreId Google: token of the subscription this purchase upgraded/downgraded
 * @param needsAcknowledge Google: purchase must be acknowledged within 3 days or it is refunded
 */
@Builder
public record StoreSubscriptionState(
        StorePlatform platform,
        String storeId,
        String productId,
        SubscriptionStatus status,
        boolean autoRenew,
        Instant startedAt,
        Instant expiresAt,
        String environment,
        String accountToken,
        String replacesStoreId,
        boolean needsAcknowledge,
        /** Current period is a free trial (introductory offer). */
        boolean inTrial,
        /** Apple Family Sharing: purchased by another family member (not supported). */
        boolean familyShared
) {
}
