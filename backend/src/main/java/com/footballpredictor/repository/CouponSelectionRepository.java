package com.footballpredictor.repository;

import com.footballpredictor.entity.CouponSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CouponSelectionRepository extends JpaRepository<CouponSelection, Long> {

    @Query("""
            SELECT s FROM CouponSelection s
            JOIN FETCH s.coupon c
            JOIN FETCH c.user
            WHERE s.match.id = :matchId AND s.scored = false AND c.status <> com.footballpredictor.enums.CouponStatus.SCORED
            """)
    List<CouponSelection> findUnscoredByMatchId(@Param("matchId") Long matchId);

    List<CouponSelection> findByCouponIdOrderByCreatedAtAsc(Long couponId);

    @Query("""
            SELECT s FROM CouponSelection s
            JOIN FETCH s.match
            WHERE s.scored = false
            """)
    List<CouponSelection> findByScoredFalse();
}
