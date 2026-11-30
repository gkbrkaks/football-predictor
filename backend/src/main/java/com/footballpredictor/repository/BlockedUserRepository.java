package com.footballpredictor.repository;

import com.footballpredictor.entity.BlockedUser;
import com.footballpredictor.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, Long> {

    Optional<BlockedUser> findByBlockerAndBlocked(User blocker, User blocked);

    boolean existsByBlockerAndBlocked(User blocker, User blocked);

    @Query("""
            SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END FROM BlockedUser b
            WHERE (b.blocker.id = :userIdA AND b.blocked.id = :userIdB)
               OR (b.blocker.id = :userIdB AND b.blocked.id = :userIdA)
            """)
    boolean isBlockedEitherWay(@Param("userIdA") Long userIdA, @Param("userIdB") Long userIdB);

    /** Users the given user blocked or was blocked by. */
    @Query("""
            SELECT CASE WHEN b.blocker.id = :userId THEN b.blocked.id ELSE b.blocker.id END
            FROM BlockedUser b WHERE b.blocker.id = :userId OR b.blocked.id = :userId
            """)
    java.util.List<Long> findBlockRelatedUserIds(@Param("userId") Long userId);
}
