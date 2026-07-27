package com.footballpredictor.service;

import com.footballpredictor.entity.Notification;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional
    public Notification notify(User user, NotificationType type, String title, String body, String dataJson) {
        return notify(user, type, title, body, dataJson, null);
    }

    @Transactional
    public Notification notify(User user, NotificationType type, String title, String body,
                               String dataJson, Long relatedEntityId) {
        return notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .dataJson(dataJson)
                .relatedEntityId(relatedEntityId)
                .read(false)
                .build());
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotifications(User user) {
        return notificationRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(User user) {
        return notificationRepository.countByUserAndReadFalse(user);
    }

    @Transactional
    public void markRead(User user, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow();
        if (!notification.getUser().getId().equals(user.getId())) {
            throw new com.footballpredictor.exception.ApiException("Bildirim bulunamadı",
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        notification.setRead(true);
        notification.setReadAt(java.time.Instant.now());
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllRead(User user) {
        notificationRepository.findByUserAndReadFalseOrderByCreatedAtDesc(user)
                .forEach(n -> {
                    n.setRead(true);
                    n.setReadAt(java.time.Instant.now());
                });
    }
}
