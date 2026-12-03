package com.ninetyduel.service;

import com.ninetyduel.dto.request.LoginRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.PasswordResetCodeRepository;
import com.ninetyduel.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"football.sync.enabled=false", "spring.mail.host=smtp.test"})
@ActiveProfiles("test")
@Transactional
class PasswordResetIntegrationTest {

    @MockBean JavaMailSender mailSender;
    @Autowired PasswordResetService resetService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordResetCodeRepository codeRepository;
    @Autowired com.ninetyduel.security.JwtService jwtService;
    @Autowired org.springframework.security.core.userdetails.UserDetailsService userDetailsService;

    @Test
    void codeByMailResetsPassword() {
        String email = register();
        resetService.requestCode(email);
        String code = sentCode();

        assertThatThrownBy(() -> resetService.resetPassword(email, wrong(code), "newpass123"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo(PasswordResetService.INVALID_CODE);
        resetService.resetPassword(email, code, "newpass123");

        assertThat(authService.login(login(email, "newpass123")).getToken()).isNotBlank();
        assertThatThrownBy(() -> authService.login(login(email, "secret123"))).isInstanceOf(RuntimeException.class);
        // a used code cannot be used twice
        assertThatThrownBy(() -> resetService.resetPassword(email, code, "another123"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void passwordResetSignsOutOlderSessions() throws InterruptedException {
        String email = register();
        String oldToken = authService.login(login(email, "secret123")).getToken();
        assertThat(jwtService.isTokenValid(oldToken, userDetailsService.loadUserByUsername(email))).isTrue();

        Thread.sleep(1100); // a token's iat has whole seconds
        resetService.requestCode(email);
        resetService.resetPassword(email, sentCode(), "newpass123");

        assertThat(jwtService.isTokenValid(oldToken, userDetailsService.loadUserByUsername(email))).isFalse();
        String newToken = authService.login(login(email, "newpass123")).getToken();
        assertThat(jwtService.isTokenValid(newToken, userDetailsService.loadUserByUsername(email))).isTrue();
    }

    @Test
    void unknownEmailIsSilentAndResendIsThrottled() {
        resetService.requestCode("nobody-" + UUID.randomUUID() + "@test.dev");
        verify(mailSender, never()).send(any(SimpleMailMessage.class));

        String email = register();
        resetService.requestCode(email);
        resetService.requestCode(email); // within 60 s: ignored
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void emailLookupIgnoresCase() {
        String email = register();
        resetService.requestCode(email.toUpperCase());
        String code = sentCode();
        resetService.resetPassword("  " + email.toUpperCase() + " ", code, "newpass123");
        assertThat(authService.login(login(email, "newpass123")).getToken()).isNotBlank();
        assertThat(PasswordResetService.mask("ninetyduel@gmail.com")).isEqualTo("ni***@gmail.com");
    }

    @Test
    void tooManyWrongAttemptsBurnTheCode() {
        String email = register();
        resetService.requestCode(email);
        String code = sentCode();
        for (int i = 0; i < PasswordResetService.MAX_ATTEMPTS; i++) {
            assertThatThrownBy(() -> resetService.resetPassword(email, wrong(code), "newpass123"))
                    .isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> resetService.resetPassword(email, code, "newpass123"))
                .isInstanceOf(ApiException.class);
    }

    private String sentCode() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeastOnce()).send(captor.capture());
        Matcher m = Pattern.compile("(\\d{6})").matcher(captor.getValue().getSubject());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    private String register() {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("pr" + s);
        req.setEmail("pr" + s + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return req.getEmail();
    }

    private static LoginRequest login(String email, String password) {
        LoginRequest r = new LoginRequest();
        r.setEmail(email);
        r.setPassword(password);
        return r;
    }
}
