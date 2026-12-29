package com.ninetyduel.entity;

import com.ninetyduel.enums.SupportCategory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** A "Bize yazın" message sent from the app. */
@Entity
@Table(name = "support_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportCategory category;

    @Column(nullable = false, length = 2000)
    private String message;

    @Column(name = "app_version", length = 20)
    private String appVersion;

    @Column(length = 10)
    private String platform;

    @Column(length = 5)
    private String language;

    /** NEW, READ or ANSWERED (set on the admin page). */
    @Builder.Default
    @Column(nullable = false, length = 10)
    private String status = "NEW";

    @Builder.Default
    @Column(nullable = false)
    private boolean emailed = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
