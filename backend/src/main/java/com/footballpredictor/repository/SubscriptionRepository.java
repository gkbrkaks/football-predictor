package com.footballpredictor.repository;

import com.footballpredictor.entity.Subscription;
import com.footballpredictor.entity.User;
import com.footballpredictor.service.premium.StorePlatform;
import com.footballpredictor.service.premium.SubscriptionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByPlatformAndStoreId(StorePlatform platform, String storeId);

    List<Subscription> findByUserOrderByExpiresAtDesc(User user);

    @Query("""
            SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END FROM Subscription s
            WHERE s.user = :user AND s.status IN :statuses AND s.expiresAt > :now
            """)
    boolean existsEntitled(@Param("user") User user,
                           @Param("statuses") Collection<SubscriptionStatus> statuses,
                           @Param("now") Instant now);

    @Query("""
            SELECT DISTINCT s.user.id FROM Subscription s
            WHERE s.user.id IN :userIds AND s.status IN :statuses AND s.expiresAt > :now
            """)
    List<Long> findEntitledUserIds(@Param("userIds") Collection<Long> userIds,
                                   @Param("statuses") Collection<SubscriptionStatus> statuses,
                                   @Param("now") Instant now);

    /** Subscriptions whose state may have changed without us hearing about it (missed notification). */
    @Query("""
            SELECT s FROM Subscription s
            WHERE s.status IN :statuses AND s.replacedBy IS NULL
            AND (s.expiresAt IS NULL OR s.expiresAt < :before)
            ORDER BY s.lastVerifiedAt ASC
            """)
    List<Subscription> findDueForReconciliation(@Param("statuses") Collection<SubscriptionStatus> statuses,
                                                @Param("before") Instant before,
                                                Pageable page);
}
