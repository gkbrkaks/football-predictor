package com.footballpredictor.entity;

import com.footballpredictor.service.premium.StorePlatform;
import com.footballpredictor.service.premium.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/** A premium subscription bought through the App Store or Google Play. */
@Entity
@Table(name = "subscriptions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_subscriptions_store", columnNames = {"platform", "store_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StorePlatform platform;

    /** Apple originalTransactionId or Google purchaseToken. */
    @Column(name = "store_id", nullable = false, length = 512)
    private String storeId;

    @Column(name = "product_id", nullable = false, length = 150)
    private String productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(length = 20)
    private String environment;

    /** Current period is a free trial. */
    @Column(name = "in_trial", nullable = false)
    private boolean inTrial;

    /** Google upgrade/downgrade issues a new purchase token; the old row points to the new one. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaced_by_id")
    private Subscription replacedBy;

    @Column(name = "last_verified_at", nullable = false)
    private Instant lastVerifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean grantsAccessAt(Instant now) {
        return status.grantsAccess() && expiresAt != null && expiresAt.isAfter(now);
    }
}
