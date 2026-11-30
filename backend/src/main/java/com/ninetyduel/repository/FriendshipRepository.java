package com.ninetyduel.repository;

import com.ninetyduel.entity.Friendship;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.FriendshipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {
    Optional<Friendship> findByRequesterAndAddressee(User requester, User addressee);

    @Query("""
            SELECT f FROM Friendship f
            WHERE f.status = :status
              AND (f.requester = :user OR f.addressee = :user)
            """)
    List<Friendship> findByUserAndStatus(@Param("user") User user, @Param("status") FriendshipStatus status);

    long countByStatusAndRequesterOrAddressee(FriendshipStatus status, User requester, User addressee);
}
