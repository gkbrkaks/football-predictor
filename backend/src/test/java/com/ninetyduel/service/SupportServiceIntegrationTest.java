package com.ninetyduel.service;

import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.request.SupportMessageRequest;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.SupportCategory;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.SupportMessageRepository;
import com.ninetyduel.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {"football.sync.enabled=false", "app.support.daily-limit=2"})
@ActiveProfiles("test")
@Transactional
class SupportServiceIntegrationTest {

    @MockBean MailService mailService;
    @Autowired SupportService supportService;
    @Autowired SupportMessageRepository repository;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;

    @Test
    void messageIsStoredAndEmailedWithReplyToTheUser() {
        when(mailService.send(anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        User user = register();
        supportService.send(user, new SupportMessageRequest(SupportCategory.PREMIUM, "  Premium aldım ama açılmadı  ", "1.2.0", "ANDROID"));

        var saved = repository.findAll().stream().filter(m -> m.getUser().getId().equals(user.getId())).findFirst().orElseThrow();
        assertThat(saved.getMessage()).isEqualTo("Premium aldım ama açılmadı");
        assertThat(saved.getPlatform()).isEqualTo("android");
        assertThat(saved.isEmailed()).isTrue();
        verify(mailService).send(eq("support@ninetyduel.com"), contains("Premium / ödeme"), contains("Premium aldım"), eq(user.getEmail()));
    }

    @Test
    void shortMessagesAndTooManyMessagesAreRefused() {
        User user = register();
        assertThatThrownBy(() -> supportService.send(user, new SupportMessageRequest(SupportCategory.BUG, "kısa      ", null, null)))
                .isInstanceOf(ApiException.class);
        supportService.send(user, new SupportMessageRequest(SupportCategory.BUG, "Birinci hata mesajı", null, "web"));
        supportService.send(user, new SupportMessageRequest(SupportCategory.IDEA, "İkinci öneri mesajı", null, "web"));
        assertThatThrownBy(() -> supportService.send(user, new SupportMessageRequest(SupportCategory.OTHER, "Üçüncü mesaj burada", null, "web")))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("SUPPORT_LIMIT");
    }

    private User register() {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("sup" + s);
        req.setEmail("sup" + s + "@test.dev");
        req.setPassword("secret123");
        authService.register(req);
        return userRepository.findByEmail("sup" + s + "@test.dev").orElseThrow();
    }
}
