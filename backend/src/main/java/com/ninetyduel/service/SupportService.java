package com.ninetyduel.service;

import com.ninetyduel.dto.request.SupportMessageRequest;
import com.ninetyduel.entity.SupportMessage;
import com.ninetyduel.entity.User;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.SupportMessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/** "Bize yazın": stores the message, e-mails it to support (reply goes straight to the user). */
@Service
@Slf4j
public class SupportService {

    private static final Set<String> PLATFORMS = Set.of("ios", "android", "web");

    private final SupportMessageRepository repository;
    private final MailService mailService;
    private final String supportEmail;
    private final int dailyLimit;

    public SupportService(SupportMessageRepository repository, MailService mailService,
                          @Value("${app.support.email:support@ninetyduel.com}") String supportEmail,
                          @Value("${app.support.daily-limit:5}") int dailyLimit) {
        this.repository = repository;
        this.mailService = mailService;
        this.supportEmail = supportEmail;
        this.dailyLimit = dailyLimit;
    }

    @Transactional
    public void send(User user, SupportMessageRequest request) {
        String text = request.message() == null ? "" : request.message().trim();
        if (text.length() < 10) {
            throw new ApiException("Mesaj en az 10 karakter olmalı.", HttpStatus.BAD_REQUEST);
        }
        if (repository.countByUserAndCreatedAtAfter(user, Instant.now().minus(Duration.ofDays(1))) >= dailyLimit) {
            throw new ApiException("Bugün çok fazla mesaj gönderdin. Lütfen yarın tekrar dene.",
                    HttpStatus.TOO_MANY_REQUESTS, "SUPPORT_LIMIT");
        }
        String platform = request.platform() == null ? null : request.platform().toLowerCase();
        SupportMessage saved = repository.save(SupportMessage.builder()
                .user(user)
                .category(request.category())
                .message(text)
                .appVersion(request.appVersion())
                .platform(PLATFORMS.contains(platform) ? platform : null)
                .language(user.getLanguage())
                .build());

        String subject = "[NinetyDuel] " + label(saved) + " · " + user.getUsername() + " (#" + saved.getId() + ")";
        String body = text + "\n\n---\n"
                + "Kullanıcı: " + user.getUsername() + " (id " + user.getId() + ")\n"
                + "E-posta: " + user.getEmail() + "\n"
                + "Konu: " + label(saved) + "\n"
                + "Uygulama: " + nz(saved.getAppVersion()) + " · " + nz(saved.getPlatform()) + " · dil " + nz(saved.getLanguage()) + "\n"
                + "Yanıtla dersen e-posta doğrudan kullanıcıya gider.";
        boolean sent = mailService.send(supportEmail, subject, body, user.getEmail());
        saved.setEmailed(sent);
        log.info("Support message #{} from user {} ({}), e-mailed: {}", saved.getId(), user.getId(), saved.getCategory(), sent);
    }

    private static String label(SupportMessage m) {
        return switch (m.getCategory()) {
            case BUG -> "Hata bildirimi";
            case PREMIUM -> "Premium / ödeme";
            case IDEA -> "Öneri";
            case ACCOUNT -> "Hesap";
            case OTHER -> "Diğer";
        };
    }

    private static String nz(String s) {
        return s == null || s.isBlank() ? "?" : s;
    }
}
