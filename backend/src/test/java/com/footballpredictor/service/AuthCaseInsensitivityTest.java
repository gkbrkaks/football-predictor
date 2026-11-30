package com.footballpredictor.service;

import com.footballpredictor.dto.request.LoginRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class AuthCaseInsensitivityTest {

    @Autowired AuthService authService;

    @Test
    void emailIsStoredLowerCaseAndUniqueIgnoringCase() {
        String s = UUID.randomUUID().toString().substring(0, 6);
        var res = authService.register(req("Mixed" + s, " Mixed" + s + "@Test.DEV "));
        assertThat(res.getUser().getEmail()).isEqualTo("mixed" + s + "@test.dev");

        assertThatThrownBy(() -> authService.register(req("other" + s, "MIXED" + s + "@test.dev")))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> authService.register(req("MIXED" + s, "x" + s + "@test.dev")))
                .isInstanceOf(ApiException.class);

        LoginRequest login = new LoginRequest();
        login.setEmail("MIXED" + s + "@TEST.dev");
        login.setPassword("secret123");
        assertThat(authService.login(login).getToken()).isNotBlank();
    }

    private static RegisterRequest req(String username, String email) {
        RegisterRequest r = new RegisterRequest();
        r.setUsername(username);
        r.setEmail(email);
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        return r;
    }
}
