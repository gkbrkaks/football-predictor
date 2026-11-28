package com.footballpredictor.repository;

import com.footballpredictor.entity.StoreNotification;
import com.footballpredictor.service.premium.StorePlatform;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreNotificationRepository extends JpaRepository<StoreNotification, Long> {
    boolean existsByPlatformAndNotificationIdAndProcessedTrue(StorePlatform platform, String notificationId);

    java.util.Optional<StoreNotification> findByPlatformAndNotificationId(StorePlatform platform, String notificationId);
}
