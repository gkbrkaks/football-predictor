package com.footballpredictor.service.premium;

/** Store-independent subscription state. */
public enum SubscriptionStatus {
    /** Paid and current (auto renew may be off: then it simply ends at expiresAt). */
    ACTIVE,
    /** Renewal payment failed, store still grants access during the grace period. */
    GRACE_PERIOD,
    /** Renewal payment failed, no access while the store retries (Apple billing retry / Google on hold). */
    BILLING_RETRY,
    PAUSED,
    /** Purchase not completed yet (e.g. pending payment method). */
    PENDING,
    EXPIRED,
    /** Refunded or revoked by the store. */
    REVOKED;

    public boolean grantsAccess() {
        return this == ACTIVE || this == GRACE_PERIOD;
    }
}
