package com.ninetyduel.service;

import com.ninetyduel.entity.Notification;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Transactional
    public Notification notify(User user, NotificationType type, String title, String body, String dataJson) {
        return notify(user, type, title, body, dataJson, null);
    }

    @Transactional
    public Notification notify(User user, NotificationType type, String title, String body,
                               String dataJson, Long relatedEntityId) {
        // written in the receiver's app language (the texts are Turkish in the code)
        title = com.ninetyduel.i18n.ServerMessages.translate(user.getLanguage(), title);
        body = com.ninetyduel.i18n.ServerMessages.translate(user.getLanguage(), body);
        Notification saved = notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .dataJson(dataJson)
                .relatedEntityId(relatedEntityId)
                .read(false)
                .build());
        // push to the phone once this transaction has committed (see PushService)
        events.publishEvent(new com.ninetyduel.service.push.NotificationCreatedEvent(
                saved.getId(), user.getId(), type, title, body, dataJson));
        return saved;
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
            throw new com.ninetyduel.exception.ApiException("Bildirim bulunamadı",
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        if (notification.isRead()) {
            return;
        }
        notification.setRead(true);
        notification.setReadAt(java.time.Instant.now());
        notificationRepository.save(notification);
        events.publishEvent(new com.ninetyduel.service.push.BadgeChangedEvent(user.getId()));
    }

    @Transactional
    public void markAllRead(User user) {
        List<Notification> unread = notificationRepository.findByUserAndReadFalseOrderByCreatedAtDesc(user);
        unread.forEach(n -> {
            n.setRead(true);
            n.setReadAt(java.time.Instant.now());
        });
        if (!unread.isEmpty()) {
            events.publishEvent(new com.ninetyduel.service.push.BadgeChangedEvent(user.getId()));
        }
    }
}
