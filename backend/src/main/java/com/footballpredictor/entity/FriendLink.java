package com.footballpredictor.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "friend_links", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_low_id", "user_high_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FriendLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_low_id", nullable = false)
    private Long userLowId;

    @Column(name = "user_high_id", nullable = false)
    private Long userHighId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_low_id", insertable = false, updatable = false)
    private User userLow;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_high_id", insertable = false, updatable = false)
    private User userHigh;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static long[] canonicalPair(long userIdA, long userIdB) {
        return userIdA < userIdB
                ? new long[]{userIdA, userIdB}
                : new long[]{userIdB, userIdA};
    }
}
