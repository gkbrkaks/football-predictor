package com.ninetyduel.repository;

import com.ninetyduel.entity.FriendRequest;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.FriendRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendRequestRepository extends JpaRepository<FriendRequest, Long> {

    List<FriendRequest> findByReceiverAndStatusOrderByCreatedAtDesc(User receiver, FriendRequestStatus status);

    List<FriendRequest> findBySenderAndStatusOrderByCreatedAtDesc(User sender, FriendRequestStatus status);

    @Query("""
            SELECT fr FROM FriendRequest fr
            WHERE fr.status = 'PENDING'
            AND ((fr.sender.id = :userIdA AND fr.receiver.id = :userIdB)
              OR (fr.sender.id = :userIdB AND fr.receiver.id = :userIdA))
            """)
    Optional<FriendRequest> findPendingBetween(@Param("userIdA") Long userIdA, @Param("userIdB") Long userIdB);

    long countByReceiverAndStatus(User receiver, FriendRequestStatus status);

    long countBySenderAndStatus(User sender, FriendRequestStatus status);
}
