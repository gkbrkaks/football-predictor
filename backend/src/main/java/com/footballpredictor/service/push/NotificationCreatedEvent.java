package com.footballpredictor.service.push;

import com.footballpredictor.enums.NotificationType;

/** Published when an in-app notification is stored; the push goes out after the transaction commits. */
public record NotificationCreatedEvent(Long notificationId, Long userId, NotificationType type,
                                       String title, String body, String dataJson) {}
