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

    /** Settled matches that still have unscored selections (missed scoring run). */
    @Query("""
            SELECT DISTINCT s.match FROM CouponSelection s
            WHERE s.scored = false
            AND s.match.status IN (com.footballpredictor.enums.MatchStatus.FINISHED,
                                   com.footballpredictor.enums.MatchStatus.CANCELLED,
                                   com.footballpredictor.enums.MatchStatus.ABANDONED)
            """)
    List<com.footballpredictor.entity.Match> findSettledMatchesWithUnscoredSelections();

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
}
