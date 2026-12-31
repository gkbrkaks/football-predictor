package com.ninetyduel.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /**
     * Opaque id sent to the stores with every purchase (iOS appAccountToken, Android
     * obfuscatedAccountId) so a receipt can only ever unlock premium for this account.
     */
    @Column(name = "store_account_token", unique = true)
    private java.util.UUID storeAccountToken;

    /** Set when the account was deleted (personal data removed, row kept anonymised for history). */
    @Column(name = "age_confirmed_at")
    private Instant ageConfirmedAt;

    /** When the user accepted the Terms of Use and Privacy Policy at sign-up (null: older app version). */
    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    /** When the user accepted the "no real money" info screen (null = show it). */
    @Column(name = "disclaimer_accepted_at")
    private Instant disclaimerAcceptedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    /** JWTs issued before this moment are rejected (set on password reset). Whole seconds, like the token's iat. */
    @Column(name = "tokens_valid_after")
    private Instant tokensValidAfter;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "league_id", nullable = false)
    private League league;

    @Column(nullable = false)
    private int xp = 0;

    @Column(nullable = false)
    private int level = 1;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "public_user_code", nullable = false, unique = true, length = 20)
    private String publicUserCode;

    /** EMAIL or GOOGLE: how the account was created. */
    @Builder.Default
    @Column(name = "auth_provider", nullable = false, length = 16)
    private String authProvider = "EMAIL";

    /** Google account id ("sub") once the user has signed in with Google. */
    @Column(name = "google_sub", length = 64)
    private String googleSub;

    @Column(name = "username_changed_at")
    private Instant usernameChangedAt;

    @Column(name = "display_name", length = 100)
    private String displayName;

    /** App language (tr, en, de, ...); notifications and e-mails use it. Null: Turkish. */
    @Column(name = "language", length = 8)
    private String language;

    /** Push notification preferences (categories in {@link com.ninetyduel.service.push.PushCategory}). */
    @Builder.Default
    @Column(name = "push_coupons", nullable = false)
    private boolean pushCoupons = true;

    @Builder.Default
    @Column(name = "push_credits", nullable = false)
    private boolean pushCredits = true;

    @Builder.Default
    @Column(name = "push_friends", nullable = false)
    private boolean pushFriends = true;

    @Builder.Default
    @Column(name = "push_leagues", nullable = false)
    private boolean pushLeagues = true;

    /** Premium: push when a followed player submits a coupon. */
    @Builder.Default
    @Column(name = "push_following", nullable = false)
    private boolean pushFollowing = true;

    /** Friends with premium may see this player's coupons. */
    @Builder.Default
    @Column(name = "share_coupons", nullable = false)
    private boolean shareCoupons = true;

    @Column(name = "searchable_by_code", nullable = false)
    private boolean searchableByCode = true;

    @Column(nullable = false)
    private int credits = 1000;

    @Column(name = "max_credits", nullable = false)
    private int maxCredits = 1000;

    @Column(name = "credits_refreshed_at", nullable = false)
    private Instant creditsRefreshedAt = Instant.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
