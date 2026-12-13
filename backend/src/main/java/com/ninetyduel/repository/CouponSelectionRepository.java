package com.ninetyduel.repository;

import com.ninetyduel.entity.CouponSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CouponSelectionRepository extends JpaRepository<CouponSelection, Long> {

    @Query("""
            SELECT s FROM CouponSelection s
            JOIN FETCH s.coupon c
            JOIN FETCH c.user
            WHERE s.match.id = :matchId AND s.scored = false
            """)
    List<CouponSelection> findUnscoredByMatchId(@Param("matchId") Long matchId);

    List<CouponSelection> findByCouponIdOrderByCreatedAtAsc(Long couponId);

    boolean existsByCouponIdAndSettlement(Long couponId, com.ninetyduel.enums.SettlementResult settlement);

    /** Settled matches that still have unscored selections (missed scoring run). */
    @Query("""
            SELECT DISTINCT s.match FROM CouponSelection s
            WHERE s.scored = false
            AND s.match.status IN (com.ninetyduel.enums.MatchStatus.FINISHED,
                                   com.ninetyduel.enums.MatchStatus.CANCELLED,
                                   com.ninetyduel.enums.MatchStatus.ABANDONED)
            """)
    List<com.ninetyduel.entity.Match> findSettledMatchesWithUnscoredSelections();

    @Query("""
            SELECT s FROM CouponSelection s
            JOIN FETCH s.match
            WHERE s.scored = false
            """)
    List<CouponSelection> findByScoredFalse();

    /** Settled selections of the given users, newest match first (head-to-head comparison). */
    @Query("""
            SELECT cs FROM CouponSelection cs JOIN FETCH cs.coupon c JOIN FETCH cs.match m
            WHERE c.user.id IN :userIds AND cs.settlement IS NOT NULL
            ORDER BY m.kickoffAt DESC, cs.id ASC
            """)
    List<CouponSelection> findSettledByUserIds(@Param("userIds") java.util.Collection<Long> userIds);

    /** All picks of the user's coupons created since {@code since} (settled or not). */
    @Query("""
            SELECT cs FROM CouponSelection cs JOIN cs.coupon c
            WHERE c.user.id = :userId AND c.createdAt >= :since
            """)
    List<CouponSelection> findByUserSince(@Param("userId") Long userId, @Param("since") java.time.Instant since);
}
