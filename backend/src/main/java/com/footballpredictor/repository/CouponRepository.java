package com.footballpredictor.repository;

import com.footballpredictor.entity.Coupon;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.CouponContext;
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

    Optional<Coupon> findFirstByUserOrderByCreatedAtDesc(User user);

    Optional<Coupon> findFirstByUserAndContextAndLeagueIsNullOrderByCreatedAtDesc(
            User user, CouponContext context);

    Optional<Coupon> findFirstByUserAndContextAndLeague_IdOrderByCreatedAtDesc(
            User user, CouponContext context, Long leagueId);

    @Query("""
            SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
            FROM Coupon c JOIN c.selections s
            WHERE c.user = :user AND c.context = :context
            AND (:leagueId IS NULL AND c.league IS NULL OR c.league.id = :leagueId)
            AND s.match.id = :matchId
            AND c.status <> com.footballpredictor.enums.CouponStatus.SCORED
            """)
    boolean existsActiveCouponForMatch(
            @Param("user") User user,
            @Param("context") CouponContext context,
            @Param("leagueId") Long leagueId,
            @Param("matchId") Long matchId);

    List<Coupon> findByUserAndContextOrderByCreatedAtDesc(User user, CouponContext context);

    @Modifying
    @Query("DELETE FROM Coupon c WHERE c.createdAt < :cutoff AND c.status = com.footballpredictor.enums.CouponStatus.SCORED")
    int deleteScoredCreatedBefore(@Param("cutoff") Instant cutoff);

    /** [userId, coupon count, won coupon count, total points] for scored coupons. */
    @Query("""
            SELECT c.user.id, COUNT(c), SUM(CASE WHEN c.totalPoints > 0 THEN 1 ELSE 0 END), COALESCE(SUM(c.totalPoints), 0)
            FROM Coupon c WHERE c.user.id IN :userIds AND c.status = com.footballpredictor.enums.CouponStatus.SCORED
            GROUP BY c.user.id
            """)
    List<Object[]> scoredCouponStats(@Param("userIds") java.util.Collection<Long> userIds);
}
