package com.footballpredictor.repository;

import com.footballpredictor.entity.FriendLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendLinkRepository extends JpaRepository<FriendLink, Long> {

    Optional<FriendLink> findByUserLowIdAndUserHighId(Long userLowId, Long userHighId);

    @Query("""
            SELECT fl FROM FriendLink fl
            WHERE fl.userLowId = :userId OR fl.userHighId = :userId
            ORDER BY fl.createdAt DESC
            """)
    List<FriendLink> findAllByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(fl) FROM FriendLink fl WHERE fl.userLowId = :userId OR fl.userHighId = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT CASE WHEN COUNT(fl) > 0 THEN true ELSE false END FROM FriendLink fl
            WHERE (fl.userLowId = :userIdA AND fl.userHighId = :userIdB)
               OR (fl.userLowId = :userIdB AND fl.userHighId = :userIdA)
            """)
    boolean areFriends(@Param("userIdA") Long userIdA, @Param("userIdB") Long userIdB);
}
