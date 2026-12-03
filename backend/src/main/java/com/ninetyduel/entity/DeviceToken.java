package com.ninetyduel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** FCM registration token of one app install. */
@Entity
@Table(name = "device_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 512)
    private String token;

    /** IOS | ANDROID */
    @Column(nullable = false, length = 10)
    private String platform;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    /** This install can take a badge-only push (newer app builds say so when registering). */
    @Column(name = "silent_badge", nullable = false)
    @Builder.Default
    private boolean silentBadge = false;
}
