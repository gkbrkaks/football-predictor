package com.ninetyduel.service;

import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class TermsAcceptanceTest {

    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;

    @Test
    void acceptanceDateIsStoredOnlyWhenTheAppSentIt() {
        String a = register("terms", true);
        String b = register("oldapp", false);

        var accepted = userRepository.findByEmail(a).orElseThrow();
        assertThat(accepted.getTermsAcceptedAt()).isNotNull();
        assertThat(accepted.getAgeConfirmedAt()).isNotNull();

        var oldApp = userRepository.findByEmail(b).orElseThrow();
        assertThat(oldApp.getTermsAcceptedAt()).isNull();
        assertThat(oldApp.getAgeConfirmedAt()).isNotNull();
    }

    private String register(String name, boolean terms) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        r.setTermsAccepted(terms);
        authService.register(r);
        return name + s + "@test.dev";
    }
}
