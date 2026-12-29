package com.ninetyduel.service.push;

import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.response.NotificationSettingsResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.NotificationType;
import com.ninetyduel.repository.DeviceTokenRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.AuthService;
import com.ninetyduel.service.FriendService;
import com.ninetyduel.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Not @Transactional on purpose: the push is sent after the transaction commits. */
@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
class PushServiceIntegrationTest {

    @MockBean FcmClient fcmClient;
    @Autowired PushService pushService;
    @Autowired DeviceService deviceService;
    @Autowired NotificationService notificationService;
    @Autowired FriendService friendService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired DeviceTokenRepository deviceTokenRepository;

    @BeforeEach
    void enableFcm() {
        when(fcmClient.isEnabled()).thenReturn(true);
        when(fcmClient.send(anyString(), anyString(), anyString(), anyMap(), anyLong())).thenReturn(FcmClient.Result.SENT);
        when(fcmClient.sendBadge(anyString(), anyLong())).thenReturn(FcmClient.Result.SENT);
    }

    @Test
    void readingNotificationsResetsTheIphoneBadge() {
        User fatma = register("fatma");
        String iphone = "tok-" + UUID.randomUUID();
        String android = "tok-" + UUID.randomUUID();
        String oldIphone = "tok-" + UUID.randomUUID();
        deviceService.register(fatma, iphone, "ios", true);
        deviceService.register(fatma, android, "android", true);
        deviceService.register(fatma, oldIphone, "ios"); // older build: no badge-only pushes
        // registering (every app launch) corrects a stale badge on the iPhone
        verify(fcmClient, timeout(3000)).sendBadge(iphone, 0L);
        verify(fcmClient, after(300).never()).sendBadge(eq(android), anyLong());
        verify(fcmClient, never()).sendBadge(eq(oldIphone), anyLong());
        clearInvocations(fcmClient);

        notificationService.notify(fatma, NotificationType.CREDIT_REFILL, "Kredi", "Yüklendi", null);
        notificationService.notify(fatma, NotificationType.CREDIT_REFILL, "Kredi", "Yüklendi", null);

        notificationService.markAllRead(fatma);

        verify(fcmClient, timeout(3000)).sendBadge(iphone, 0L);
        verify(fcmClient, never()).sendBadge(eq(android), anyLong());
        verify(fcmClient, never()).sendBadge(eq(oldIphone), anyLong());

        clearInvocations(fcmClient);
        notificationService.markAllRead(fatma); // nothing unread any more: no push
        verify(fcmClient, after(500).never()).sendBadge(anyString(), anyLong());
    }

    @Test
    void friendRequestIsPushedAfterCommitWithNavigationData() {
        User ali = register("ali");
        User ayse = register("ayse");
        String token = "tok-" + UUID.randomUUID();
        deviceService.register(ayse, token, "ios");

        com.ninetyduel.dto.request.SendFriendRequestRequest req = new com.ninetyduel.dto.request.SendFriendRequestRequest();
        req.setUserId(ayse.getId());
        friendService.sendRequest(ali, req);

        verify(fcmClient, timeout(3000)).send(eq(token), contains("arkadaşlık isteği"), contains("seninle arkadaş olmak istiyor"),
                argThat((Map<String, String> d) -> "FRIEND_REQUEST".equals(d.get("type")) && d.containsKey("friendRequestId")),
                anyLong());
    }

    @Test
    void switchedOffCategoryAndInAppOnlyTypesAreNotPushed() {
        User cem = register("cem");
        deviceService.register(cem, "tok-" + UUID.randomUUID(), "android");
        deviceService.update(cem, new NotificationSettingsResponse(false, true, true, true, null));

        assertThat(pushService.send(event(cem, NotificationType.MATCH_RESULT))).isZero();   // coupons off
        assertThat(pushService.send(event(cem, NotificationType.ACHIEVEMENT))).isZero();    // never pushed
        assertThat(pushService.send(event(cem, NotificationType.CREDIT_REFILL))).isEqualTo(1);
    }

    @Test
    void unregisteredTokenIsDeletedAndTokensMoveWithTheLogin() {
        User deniz = register("deniz");
        User ece = register("ece");
        String token = "tok-" + UUID.randomUUID();
        deviceService.register(deniz, token, "ios");
        deviceService.register(ece, token, "ios"); // same phone, other account
        assertThat(deviceTokenRepository.findByToken(token).orElseThrow().getUser().getId()).isEqualTo(ece.getId());

        when(fcmClient.send(eq(token), anyString(), anyString(), anyMap(), anyLong())).thenReturn(FcmClient.Result.UNREGISTERED);
        assertThat(pushService.send(event(ece, NotificationType.LEAGUE_INVITATION))).isZero();
        assertThat(deviceTokenRepository.findByToken(token)).isEmpty();
    }

    private static NotificationCreatedEvent event(User user, NotificationType type) {
        return new NotificationCreatedEvent(1L, user.getId(), type, "Başlık", "Metin", "{\"leagueId\":5}");
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }
}
