package com.ninetyduel.repository;

import com.ninetyduel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    java.util.Optional<User> findByStoreAccountToken(java.util.UUID storeAccountToken);

    Optional<User> findByEmail(String email);

    Optional<User> findByGoogleSub(String googleSub);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("update User u set u.language = :language where u.email = :email")
    int updateLanguage(@Param("email") String email, @Param("language") String language);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "update users set last_seen_at = now(), last_platform = coalesce(:platform, last_platform) where email = :email", nativeQuery = true)
    int touchLastSeen(@Param("email") String email, @Param("platform") String platform);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "insert into user_activity_days (user_id, day) "
            + "select id, (now() at time zone 'Europe/Istanbul')::date from users where email = :email "
            + "on conflict do nothing", nativeQuery = true)
    int recordActivityDay(@Param("email") String email);
    Optional<User> findFirstByEmailIgnoreCase(String email);
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByUsername(String username);
    boolean existsByPublicUserCode(String publicUserCode);
    Optional<User> findByPublicUserCode(String publicUserCode);

    @Query("""
            SELECT u FROM User u
            WHERE u.id <> :currentUserId
            AND (LOWER(u.username) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.displayName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR (:includeCode = true AND u.searchableByCode = true AND UPPER(u.publicUserCode) = UPPER(:query)))
            ORDER BY u.username
            """)
    List<User> searchUsers(@Param("currentUserId") Long currentUserId,
                           @Param("query") String query,
                           @Param("includeCode") boolean includeCode,
                           org.springframework.data.domain.Pageable pageable);
}
