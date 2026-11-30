package com.footballpredictor.enums;

public enum CreditTransactionType {
    INITIAL_CREDIT,
    /** Every Monday, +1000 per league the player is in. */
    WEEKLY_CREDIT,
    /** No longer granted (test-phase refills); kept for old transaction rows. */
    HOURLY_BONUS,
    /** No longer granted (test-phase refills); kept for old transaction rows. */
    QUARTER_HOUR_BONUS,
    COUPON_STAKE,
    COUPON_WIN,
    COUPON_LOSS,
    COUPON_REFUND,
    ADMIN_ADJUSTMENT
}
