package com.ninetyduel.service.push;

import com.ninetyduel.dto.response.NotificationSettingsResponse;
import com.ninetyduel.entity.DeviceToken;
import com.ninetyduel.entity.User;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.DeviceTokenRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DeviceService {

    static final int MAX_DEVICES_PER_USER = 10;

    private final DeviceTokenRepository deviceTokenRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final org.springframework.context.ApplicationEventPublisher events;

    /** Registers (or moves to this user) the FCM token of this install. */
    @Transactional
    public void register(User user, String token, String platform) {
        register(user, token, platform, false);
    }

    /** @param silentBadge the app build ignores a push without title/body (badge-only pushes are safe) */
    @Transactional
    public void register(User user, String token, String platform, boolean silentBadge) {
        String p = platform == null ? "" : platform.trim().toUpperCase(Locale.ROOT);
        if (!p.equals("IOS") && !p.equals("ANDROID")) {
            throw new ApiException("Geçersiz platform", HttpStatus.BAD_REQUEST);
        }
        Instant now = Instant.now(clock);
        User managed = userRepository.findById(user.getId()).orElseThrow();
        DeviceToken device = deviceTokenRepository.findByToken(token.trim())
                .orElseGet(() -> DeviceToken.builder().token(token.trim()).createdAt(now).build());
        device.setUser(managed); // a phone that switched accounts only notifies the current one
        device.setPlatform(p);
        device.setLastSeenAt(now);
        device.setSilentBadge(silentBadge);
        deviceTokenRepository.save(device);

        List<DeviceToken> all = deviceTokenRepository.findByUserIdOrderByLastSeenAtDesc(managed.getId());
        if (all.size() > MAX_DEVICES_PER_USER) {
            deviceTokenRepository.deleteAll(all.subList(MAX_DEVICES_PER_USER, all.size()));
        }
        if (p.equals("IOS") && silentBadge) {
            // the app registers on every launch: correct a badge left over from an older push
            events.publishEvent(new BadgeChangedEvent(managed.getId()));
        }
    }

    /** Called on logout: this install stops receiving pushes for the account. */
    @Transactional
    public void unregister(User user, String token) {
        deviceTokenRepository.deleteByTokenAndUser(token.trim(), user);
    }

    @Transactional(readOnly = true)
    public NotificationSettingsResponse settings(User user) {
        User u = userRepository.findById(user.getId()).orElseThrow();
        return new NotificationSettingsResponse(u.isPushCoupons(), u.isPushCredits(), u.isPushFriends(), u.isPushLeagues(),
                u.isPushFollowing());
    }

    @Transactional
    public NotificationSettingsResponse update(User user, NotificationSettingsResponse request) {
        User u = userRepository.findById(user.getId()).orElseThrow();
        u.setPushCoupons(request.coupons());
        u.setPushCredits(request.credits());
        u.setPushFriends(request.friends());
        u.setPushLeagues(request.leagues());
        if (request.following() != null) {
            u.setPushFollowing(request.following());
        }
        userRepository.save(u);
        return settings(u);
    }
}
