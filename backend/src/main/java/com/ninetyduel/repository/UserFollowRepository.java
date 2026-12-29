package com.ninetyduel.repository;

import com.ninetyduel.entity.UserFollow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {

    @Query("SELECT f FROM UserFollow f JOIN FETCH f.followed WHERE f.follower.id = :followerId ORDER BY f.createdAt ASC")
    List<UserFollow> findByFollowerId(@Param("followerId") Long followerId);

    @Query("SELECT f FROM UserFollow f JOIN FETCH f.follower WHERE f.followed.id = :followedId")
    List<UserFollow> findByFollowedId(@Param("followedId") Long followedId);

    Optional<UserFollow> findByFollowerIdAndFollowedId(Long followerId, Long followedId);

    long countByFollowerId(Long followerId);

    long countByFollowedId(Long followedId);

    boolean existsByFollowerIdAndFollowedId(Long followerId, Long followedId);

    @Modifying
    @Query("DELETE FROM UserFollow f WHERE (f.follower.id = :a AND f.followed.id = :b) OR (f.follower.id = :b AND f.followed.id = :a)")
    int deleteBetween(@Param("a") Long a, @Param("b") Long b);
}
