package com.ninetyduel.service.push;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ninetyduel.entity.DeviceToken;
import com.ninetyduel.entity.User;
import com.ninetyduel.repository.DeviceTokenRepository;
import com.ninetyduel.repository.NotificationRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Sends the push for a stored notification. Runs after the transaction committed and off the request
 * thread, so a slow or failing FCM never delays or rolls back coupon settlement, friend requests etc.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PushService {

    private final FcmClient fcmClient;
    private final DeviceTokenRepository deviceTokenRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        try {
            send(event);
        } catch (Exception e) {
            log.warn("Push for notification {} failed: {}", event.notificationId(), e.getMessage());
        }
    }

    /** @return number of devices the push was delivered to */
    @Transactional
    public int send(NotificationCreatedEvent event) {
        if (!fcmClient.isEnabled()) {
            return 0;
        }
        Optional<PushCategory> category = PushCategory.of(event.type());
        if (category.isEmpty()) {
            return 0;
        }
        User user = userRepository.findById(event.userId()).orElse(null);
        if (user == null || user.getDeletedAt() != null || !category.get().enabledFor(user)) {
            return 0;
        }
        List<DeviceToken> devices = deviceTokenRepository.findByUserIdOrderByLastSeenAtDesc(user.getId());
        if (devices.isEmpty()) {
            return 0;
        }
        Map<String, String> data = data(event);
        long badge = notificationRepository.countByUserAndReadFalse(user);
        int sent = 0;
        for (DeviceToken device : devices) {
            FcmClient.Result result = fcmClient.send(device.getToken(), event.title(), event.body(), data, badge);
            if (result == FcmClient.Result.SENT) {
                sent++;
            } else if (result == FcmClient.Result.UNREGISTERED) {
                deviceTokenRepository.delete(device);
                log.info("Removed unregistered push token of user {}", user.getId());
            }
        }
        return sent;
    }

    /**
     * The iPhone app-icon badge is the unread count carried by the last push. After notifications are
     * read in the app, a silent badge-only push sets it to the current count (usually 0).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onBadgeChanged(BadgeChangedEvent event) {
        try {
            syncBadge(event.userId());
        } catch (Exception e) {
            log.warn("Badge update for user {} failed: {}", event.userId(), e.getMessage());
        }
    }

    /** @return number of iOS devices updated */
    @Transactional
    public int syncBadge(Long userId) {
        if (!fcmClient.isEnabled()) {
            return 0;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getDeletedAt() != null) {
            return 0;
        }
        long badge = notificationRepository.countByUserAndReadFalse(user);
        int sent = 0;
        for (DeviceToken device : deviceTokenRepository.findByUserIdOrderByLastSeenAtDesc(userId)) {
            if (!"IOS".equalsIgnoreCase(device.getPlatform())) {
                continue; // Android launchers count the notifications in the tray instead
            }
            if (!device.isSilentBadge()) {
                continue; // older builds show a badge-only push as an empty in-app banner
            }
            FcmClient.Result result = fcmClient.sendBadge(device.getToken(), badge);
            if (result == FcmClient.Result.SENT) {
                sent++;
            } else if (result == FcmClient.Result.UNREGISTERED) {
                deviceTokenRepository.delete(device);
            }
        }
        return sent;
    }

    /** type, notificationId and the notification's JSON fields as strings (e.g. couponId, leagueId). */
    private Map<String, String> data(NotificationCreatedEvent event) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("type", event.type().name());
        if (event.notificationId() != null) {
            data.put("notificationId", String.valueOf(event.notificationId()));
        }
        if (event.dataJson() != null && !event.dataJson().isBlank()) {
            try {
                Map<String, Object> extra = objectMapper.readValue(event.dataJson(), new TypeReference<>() {});
                extra.forEach((k, v) -> {
                    if (v != null && !data.containsKey(k)) {
                        data.put(k, String.valueOf(v));
                    }
                });
            } catch (Exception ignored) {
                // not JSON: the push still goes out without extra data
            }
        }
        return data;
    }
}
