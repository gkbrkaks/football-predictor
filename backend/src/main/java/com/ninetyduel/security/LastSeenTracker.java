package com.ninetyduel.security;

import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remembers when each user last made a signed-in request, for the admin page. Writes at most once per
 * {@link #INTERVAL} per user so normal app traffic does not turn into a database write per request.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LastSeenTracker {

    static final Duration INTERVAL = Duration.ofMinutes(5);
    private static final int MAX_ENTRIES = 100_000;

    private final UserRepository userRepository;
    private final Map<String, Instant> lastWritten = new ConcurrentHashMap<>();

    public void touch(String email, String userAgent) {
        if (email == null) return;
        Instant now = Instant.now();
        Instant previous = lastWritten.get(email);
        if (previous != null && previous.plus(INTERVAL).isAfter(now)) return;
        if (lastWritten.size() > MAX_ENTRIES) lastWritten.clear();
        lastWritten.put(email, now);
        try {
            userRepository.touchLastSeen(email, platform(userAgent));
            userRepository.recordActivityDay(email);
        } catch (RuntimeException ex) {
            log.warn("Could not save last seen time", ex);
        }
    }

    /** iOS app (CFNetwork), Android app (okhttp or Dalvik), a browser (web app) or unknown. */
    static String platform(String userAgent) {
        if (userAgent == null) return null;
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("cfnetwork") || ua.contains("darwin")) return "ios";
        if (ua.contains("okhttp") || ua.contains("dalvik")) return "android";
        if (ua.contains("mozilla")) return "web";
        if (ua.contains("android")) return "android";
        return null;
    }
}
