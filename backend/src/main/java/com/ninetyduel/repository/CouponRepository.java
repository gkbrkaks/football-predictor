package com.ninetyduel.repository;

import com.ninetyduel.entity.Coupon;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.CouponContext;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    List<Coupon> findByUserOrderByCreatedAtDesc(User user);

    List<Coupon> findByUserAndCreatedAtAfterOrderByCreatedAtDesc(User user, Instant since);

    long countByUserAndCreatedAtGreaterThanEqual(User user, Instant since);

    Optional<Coupon> findFirstByUserOrderByCreatedAtDesc(User user);

    Optional<Coupon> findFirstByUserAndContextAndLeagueIsNullOrderByCreatedAtDesc(
            User user, CouponContext context);

    Optional<Coupon> findFirstByUserAndContextAndLeague_IdOrderByCreatedAtDesc(
            User user, CouponContext context, Long leagueId);


    List<Coupon> findByUserAndContextOrderByCreatedAtDesc(User user, CouponContext context);

    /** Selections first: does not rely on ON DELETE CASCADE (missing in Hibernate-built schemas). */
    @Modifying
    @Query("""
            DELETE FROM CouponSelection s WHERE s.coupon.id IN (
              SELECT c.id FROM Coupon c WHERE c.createdAt < :cutoff
              AND c.status = com.ninetyduel.enums.CouponStatus.SCORED)
            """)
    int deleteSelectionsOfScoredCreatedBefore(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query("DELETE FROM Coupon c WHERE c.createdAt < :cutoff AND c.status = com.ninetyduel.enums.CouponStatus.SCORED")
    int deleteScoredCreatedBefore(@Param("cutoff") Instant cutoff);

    /** [userId, coupon count, won coupon count, total points] for scored coupons. */
    @Query("""
            SELECT c.user.id, COUNT(c), SUM(CASE WHEN c.totalPoints > 0 THEN 1 ELSE 0 END), COALESCE(SUM(c.totalPoints), 0)
            FROM Coupon c WHERE c.user.id IN :userIds AND c.status = com.ninetyduel.enums.CouponStatus.SCORED
            GROUP BY c.user.id
            """)
    List<Object[]> scoredCouponStats(@Param("userIds") java.util.Collection<Long> userIds);
}
