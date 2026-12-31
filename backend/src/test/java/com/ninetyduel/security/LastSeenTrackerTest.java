package com.ninetyduel.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LastSeenTrackerTest {

    @Test
    void recognisesEachPlatformFromTheUserAgent() {
        assertThat(LastSeenTracker.platform("NinetyDuel/14 CFNetwork/1568.100.1 Darwin/24.0.0")).isEqualTo("ios");
        assertThat(LastSeenTracker.platform("okhttp/4.12.0")).isEqualTo("android");
        assertThat(LastSeenTracker.platform("Dalvik/2.1.0 (Linux; U; Android 14; SM-A546B Build/UP1A)")).isEqualTo("android");
        assertThat(LastSeenTracker.platform("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36"))
                .isEqualTo("web");
        assertThat(LastSeenTracker.platform("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)")).isEqualTo("web");
        assertThat(LastSeenTracker.platform(null)).isNull();
        assertThat(LastSeenTracker.platform("curl/8.5.0")).isNull();
    }
}
