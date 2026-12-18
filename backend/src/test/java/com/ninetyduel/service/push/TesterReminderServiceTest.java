package com.ninetyduel.service.push;

import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.entity.User;
import com.ninetyduel.repository.DeviceTokenRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
class TesterReminderServiceTest {

    @MockBean FcmClient fcmClient;
    @Autowired DeviceService deviceService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired DeviceTokenRepository deviceTokenRepository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void enableFcm() {
        // maintained by native SQL only, so the entity-generated test schema lacks it
        jdbc.execute("alter table users add column if not exists last_seen_at timestamp with time zone");
        when(fcmClient.isEnabled()).thenReturn(true);
        when(fcmClient.send(anyString(), anyString(), anyString(), anyMap(), anyLong())).thenReturn(FcmClient.Result.SENT);
    }

    private TesterReminderService service(String until) {
        return new TesterReminderService(fcmClient, deviceTokenRepository, jdbc, until,
                Clock.fixed(Instant.now(), ZoneOffset.UTC));
    }

    @Test
    void remindsAndroidUsersWhoHaveNotOpenedTheAppTodayInTheirLanguage() {
        User away = register("away");
        User active = register("active");
        User iphone = register("iphone");
        String awayToken = "tok-" + UUID.randomUUID();
        String activeToken = "tok-" + UUID.randomUUID();
        String iphoneToken = "tok-" + UUID.randomUUID();
        deviceService.register(away, awayToken, "android");
        deviceService.register(active, activeToken, "android");
        deviceService.register(iphone, iphoneToken, "ios");
        jdbc.update("update users set last_seen_at = dateadd('DAY', -2, current_timestamp), language = 'en' where id = ?", away.getId());
        jdbc.update("update users set last_seen_at = dateadd('DAY', -2, current_timestamp) where id = ?", iphone.getId());
        jdbc.update("update users set last_seen_at = current_timestamp where id = ?", active.getId());

        service(LocalDate.now().plusDays(3).toString()).sendDailyReminder();

        verify(fcmClient).send(eq(awayToken), eq("Today's matches are waiting for you ⚽"),
                eq("Don't forget to make your predictions!"),
                argThat((Map<String, String> d) -> "DAILY_REMINDER".equals(d.get("type"))), anyLong());
        verify(fcmClient, never()).send(eq(activeToken), anyString(), anyString(), anyMap(), anyLong());
        verify(fcmClient, never()).send(eq(iphoneToken), anyString(), anyString(), anyMap(), anyLong());
    }

    @Test
    void staysOffWithoutADateAndAfterTheLastDay() {
        assertThat(service("").isActive()).isFalse();
        assertThat(service("not-a-date").isActive()).isFalse();
        assertThat(service(LocalDate.now().minusDays(2).toString()).isActive()).isFalse();
        assertThat(service(LocalDate.now().plusDays(1).toString()).isActive()).isTrue();
        assertThat(service("").sendDailyReminder()).isZero();
        verify(fcmClient, never()).send(anyString(), anyString(), anyString(), anyMap(), anyLong());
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
