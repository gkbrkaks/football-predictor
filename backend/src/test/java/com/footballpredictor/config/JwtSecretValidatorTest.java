package com.footballpredictor.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecretValidatorTest {

    @Test
    void defaultSecretFailsInProduction() {
        assertThatThrownBy(() -> validator(JwtSecretValidator.DEFAULT_SECRET).validate())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> validator("short").validate()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void strongSecretPasses() {
        assertThatCode(() -> validator("x".repeat(48)).validate()).doesNotThrowAnyException();
    }

    @Test
    void defaultSecretIsToleratedInDev() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");
        JwtProperties props = new JwtProperties();
        props.setSecret(JwtSecretValidator.DEFAULT_SECRET);
        assertThatCode(() -> new JwtSecretValidator(props, env).validate()).doesNotThrowAnyException();
    }

    private static JwtSecretValidator validator(String secret) {
        JwtProperties props = new JwtProperties();
        props.setSecret(secret);
        return new JwtSecretValidator(props, new MockEnvironment());
    }
}
