package com.footballpredictor.entity;

import com.footballpredictor.service.premium.StorePlatform;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Server-to-server notification received from a store (idempotency + audit trail). */
@Entity
@Table(name = "store_notifications", uniqueConstraints = {
        @UniqueConstraint(name = "uq_store_notifications", columnNames = {"platform", "notification_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StorePlatform platform;

    @Column(name = "notification_id", nullable = false, length = 200)
    private String notificationId;

    @Column(length = 80)
    private String type;

    @Column(name = "store_id", length = 512)
    private String storeId;

    @Column(nullable = false)
    private boolean processed;

    @Column(length = 500)
    private String error;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
}
