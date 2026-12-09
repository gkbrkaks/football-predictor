package com.ninetyduel.admin;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTest {

    // RFC 6238 appendix B test secret "12345678901234567890" (SHA-1), 8-digit vectors truncated to 6 digits.
    private static final String SECRET = Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    void matchesRfcVectors() {
        assertThat(Totp.code(SECRET, Totp.step(59))).isEqualTo("287082");
        assertThat(Totp.code(SECRET, Totp.step(1111111109))).isEqualTo("081804");
        assertThat(Totp.code(SECRET, Totp.step(1234567890))).isEqualTo("005924");
    }

    @Test
    void acceptsOneStepOfDriftOnly() {
        long now = 1_700_000_000L;
        String current = Totp.code(SECRET, Totp.step(now));
        String previous = Totp.code(SECRET, Totp.step(now) - 1);
        String old = Totp.code(SECRET, Totp.step(now) - 3);
        assertThat(Totp.matchingStep(SECRET, current, now)).isEqualTo(Totp.step(now));
        assertThat(Totp.matchingStep(SECRET, previous, now)).isEqualTo(Totp.step(now) - 1);
        assertThat(Totp.matchingStep(SECRET, old, now)).isEqualTo(-1);
        assertThat(Totp.matchingStep(SECRET, "12ab56", now)).isEqualTo(-1);
    }

    @Test
    void base32RoundTrips() {
        String s = Totp.newSecret();
        assertThat(s).hasSize(32).matches("[A-Z2-7]+");
        assertThat(Totp.base32(Totp.unbase32(s))).isEqualTo(s);
    }
}
