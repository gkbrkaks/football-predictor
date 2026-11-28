package com.footballpredictor.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Refuses to start outside dev/test with the default or a too-short JWT secret. */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtSecretValidator {

    static final String DEFAULT_SECRET = "change-me-to-a-long-random-secret-key-at-least-256-bits";
    static final int MIN_BYTES = 32;

    private final JwtProperties jwtProperties;
    private final Environment environment;

    @PostConstruct
    void validate() {
        String secret = jwtProperties.getSecret();
        boolean weak = secret == null
                || secret.equals(DEFAULT_SECRET)
                || secret.getBytes(StandardCharsets.UTF_8).length < MIN_BYTES;
        if (!weak) {
            return;
        }
        if (environment.acceptsProfiles(Profiles.of("dev", "test"))) {
            log.warn("JWT_SECRET is the default or shorter than {} bytes — fine for dev, never for production", MIN_BYTES);
            return;
        }
        throw new IllegalStateException("JWT_SECRET must be set to a random value of at least " + MIN_BYTES
                + " bytes (e.g. `openssl rand -base64 48`)");
    }
}
