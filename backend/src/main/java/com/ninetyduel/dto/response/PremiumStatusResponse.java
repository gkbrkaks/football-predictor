package com.ninetyduel.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PremiumStatusResponse {
    private boolean premium;
    /** ACTIVE, GRACE_PERIOD, BILLING_RETRY, EXPIRED, ... (null = never subscribed) */
    private String status;
    /** APPLE | GOOGLE */
    private String platform;
    private String productId;
    /** MONTHLY | YEARLY */
    private String plan;
    private Instant expiresAt;
    private boolean autoRenew;
    /** Premium is currently a free trial (expiresAt = trial end). */
    private boolean inTrial;
    /** Never subscribed before: free trial offers may be shown. The store has the final word. */
    private boolean trialEligible;
    /** Payment problem the user should fix in the store (grace period / billing retry). */
    private boolean billingIssue;
    /** Pass to the store with every purchase (iOS appAccountToken / Android obfuscatedAccountId). */
    private String accountToken;
    /** Where the user manages / cancels the subscription. */
    private String manageUrl;
    private LimitInfo privateLeagues;
    private LimitInfo publicLeagues;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LimitInfo {
        private int used;
        /** Leagues of this type the user may be in (free or premium cap). */
        private Integer limit;
        private boolean canAdd;
        /** Leagues of this type that are read-only (free plan over the limit). */
        private int readOnly;
        /** When the user may pick another active league again (null = now). */
        private Instant activeChangeAvailableAt;
    }
}
