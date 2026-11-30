package com.footballpredictor.repository;

import com.footballpredictor.entity.CreditWallet;
import com.footballpredictor.entity.League;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.LeagueType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CreditWalletRepository extends JpaRepository<CreditWallet, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM CreditWallet w WHERE w.id = :id")
    Optional<CreditWallet> findByIdForUpdate(@Param("id") Long id);

    Optional<CreditWallet> findByUserAndLeagueTypeAndLeagueIsNull(User user, LeagueType leagueType);

    Optional<CreditWallet> findByUserAndLeague(User user, League league);

    /** A premium user can have several wallets of one league type: take the oldest. */
    Optional<CreditWallet> findFirstByUserAndLeagueTypeOrderByIdAsc(User user, LeagueType leagueType);

    List<CreditWallet> findByUser(User user);

    List<CreditWallet> findAllByLeagueType(LeagueType leagueType);

    /**
     * Wallets that get the weekly credit: active account, wallet older than the week start, and the
     * player is still a member of an active league (the global wallet has no league).
     */
    @Query("""
            SELECT w FROM CreditWallet w JOIN FETCH w.user u LEFT JOIN w.league l
            WHERE u.deletedAt IS NULL AND w.createdAt < :weekStart
              AND (w.league IS NULL OR (l.active = true AND EXISTS (
                    SELECT 1 FROM LeagueMember m WHERE m.league = l AND m.user = u)))
            ORDER BY w.id
            """)
    List<CreditWallet> findEligibleForWeeklyCredit(@Param("weekStart") java.time.Instant weekStart);
}
