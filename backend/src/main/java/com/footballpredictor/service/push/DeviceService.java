package com.footballpredictor.service.push;

import com.footballpredictor.dto.response.NotificationSettingsResponse;
import com.footballpredictor.entity.DeviceToken;
import com.footballpredictor.entity.User;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.DeviceTokenRepository;
import com.footballpredictor.repository.UserRepository;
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

    /** Registers (or moves to this user) the FCM token of this install. */
    @Transactional
    public void register(User user, String token, String platform) {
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
        deviceTokenRepository.save(device);

        List<DeviceToken> all = deviceTokenRepository.findByUserIdOrderByLastSeenAtDesc(managed.getId());
        if (all.size() > MAX_DEVICES_PER_USER) {
            deviceTokenRepository.deleteAll(all.subList(MAX_DEVICES_PER_USER, all.size()));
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
        return new NotificationSettingsResponse(u.isPushCoupons(), u.isPushCredits(), u.isPushFriends(), u.isPushLeagues());
    }

    @Transactional
    public NotificationSettingsResponse update(User user, NotificationSettingsResponse request) {
        User u = userRepository.findById(user.getId()).orElseThrow();
        u.setPushCoupons(request.coupons());
        u.setPushCredits(request.credits());
        u.setPushFriends(request.friends());
        u.setPushLeagues(request.leagues());
        userRepository.save(u);
        return settings(u);
    }
}
