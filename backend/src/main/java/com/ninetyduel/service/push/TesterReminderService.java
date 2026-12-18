package com.ninetyduel.service.push;

import com.ninetyduel.i18n.ServerMessages;
import com.ninetyduel.repository.DeviceTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Daily reminder push for the Google Play closed test: Android devices whose user has not opened the
 * app today. Runs only until {@code push.tester-reminder.until} (inclusive); empty means it is off,
 * so it can never keep going after the test.
 */
@Service
@Slf4j
public class TesterReminderService {

    static final String TITLE = "Bugünün maçları seni bekliyor ⚽";
    static final String BODY = "Tahminlerini yapmayı unutma!";
    static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private final FcmClient fcmClient;
    private final DeviceTokenRepository deviceTokenRepository;
    private final JdbcTemplate jdbc;
    private final String until;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public TesterReminderService(FcmClient fcmClient, DeviceTokenRepository deviceTokenRepository, JdbcTemplate jdbc,
                                 @Value("${push.tester-reminder.until:}") String until) {
        this(fcmClient, deviceTokenRepository, jdbc, until, Clock.system(ZONE));
    }

    TesterReminderService(FcmClient fcmClient, DeviceTokenRepository deviceTokenRepository, JdbcTemplate jdbc,
                          String until, Clock clock) {
        this.fcmClient = fcmClient;
        this.deviceTokenRepository = deviceTokenRepository;
        this.jdbc = jdbc;
        this.until = until == null ? "" : until.trim();
        this.clock = clock;
    }

    public boolean isActive() {
        if (until.isEmpty()) {
            return false;
        }
        try {
            return !LocalDate.now(clock.withZone(ZONE)).isAfter(LocalDate.parse(until));
        } catch (Exception e) {
            log.warn("push.tester-reminder.until is not a date (YYYY-MM-DD): {}", until);
            return false;
        }
    }

    /** @return number of devices the reminder was delivered to */
    public int sendDailyReminder() {
        if (!isActive() || !fcmClient.isEnabled()) {
            return 0;
        }
        List<Map<String, Object>> devices = jdbc.queryForList(
                "select d.id, d.token, u.language from device_tokens d join users u on u.id = d.user_id "
                        + "where upper(d.platform) = 'ANDROID' and u.deleted_at is null "
                        + "and (u.last_seen_at is null or u.last_seen_at < ?)",
                java.sql.Timestamp.from(LocalDate.now(clock.withZone(ZONE)).atStartOfDay(ZONE).toInstant()));
        int sent = 0;
        for (Map<String, Object> d : devices) {
            String lang = (String) d.get("language");
            FcmClient.Result result = fcmClient.send((String) d.get("token"),
                    ServerMessages.translate(lang, TITLE), ServerMessages.translate(lang, BODY),
                    Map.of("type", "DAILY_REMINDER"), 0L);
            if (result == FcmClient.Result.SENT) {
                sent++;
            } else if (result == FcmClient.Result.UNREGISTERED) {
                deviceTokenRepository.deleteById(((Number) d.get("id")).longValue());
            }
        }
        log.info("Tester reminder sent to {} of {} Android devices", sent, devices.size());
        return sent;
    }
}
