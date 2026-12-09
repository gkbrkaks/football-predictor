package com.ninetyduel.service;

import com.ninetyduel.entity.PasswordResetCode;
import com.ninetyduel.entity.User;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.PasswordResetCodeRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * "Forgot password" with a 6-digit code sent by e-mail and typed into the app.
 * The answer to a request never reveals whether the e-mail belongs to an account.
 */
@Service
@Slf4j
public class PasswordResetService {

    /** Turkish reset e-mail; i18n/server-messages.json has it in the other app languages. */
    private static final String RESET_MAIL_TR = """
            Merhaba %s,

            NinetyDuel şifreni sıfırlamak için kodun:

                %s

            Kod 15 dakika geçerlidir. Bu isteği sen yapmadıysan bu e-postayı yok sayabilirsin; şifren değişmez.
            """;

    public static final String INVALID_CODE = "INVALID_RESET_CODE";
    static final Duration CODE_TTL = Duration.ofMinutes(15);
    static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    static final int MAX_CODES_PER_HOUR = 5;
    static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordResetCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final Clock clock;
    private final boolean logCodes;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository userRepository, PasswordResetCodeRepository codeRepository,
                                PasswordEncoder passwordEncoder, MailService mailService, Clock clock,
                                @Value("${app.mail.log-codes:false}") boolean logCodes) {
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailService = mailService;
        this.clock = clock;
        this.logCodes = logCodes;
    }

    @Transactional
    public void requestCode(String email) {
        Optional<User> found = findUser(email);
        log.info("Password reset requested for {}", mask(email));
        if (found.isEmpty()) {
            log.info("Password reset: no active account for {} (nothing sent)", mask(email));
            return; // same answer as for a real account
        }
        User user = found.get();
        Instant now = Instant.now(clock);
        Optional<PasswordResetCode> last = codeRepository.findFirstByUserOrderByCreatedAtDesc(user);
        if (last.isPresent() && last.get().getCreatedAt().isAfter(now.minus(RESEND_AFTER))) {
            log.info("Password reset: a code was sent to user {} less than {} s ago, not sending another",
                    user.getId(), RESEND_AFTER.toSeconds());
            return; // the previous code is still on its way
        }
        if (codeRepository.countByUserAndCreatedAtAfter(user, now.minus(Duration.ofHours(1))) >= MAX_CODES_PER_HOUR) {
            log.warn("Password reset limit reached for user {}", user.getId());
            return;
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        codeRepository.invalidateAll(user, now);
        codeRepository.save(PasswordResetCode.builder()
                .user(user)
                .codeHash(passwordEncoder.encode(code))
                .expiresAt(now.plus(CODE_TTL))
                .createdAt(now)
                .build());

        String language = com.ninetyduel.i18n.Languages.currentRequest();
        if (language == null) {
            language = user.getLanguage();
        }
        boolean sent = language != null
                ? mailService.send(user.getEmail(),
                        com.ninetyduel.i18n.ServerMessages.translate(language, "Şifre sıfırlama kodun: " + code),
                        com.ninetyduel.i18n.ServerMessages.translate(language, RESET_MAIL_TR.formatted(user.getUsername(), code)))
                : mailService.send(user.getEmail(), "Şifre sıfırlama kodun: " + code, """
                Merhaba %s,

                NinetyDuel şifreni sıfırlamak için kodun:

                    %s

                Kod 15 dakika geçerlidir. Bu isteği sen yapmadıysan bu e-postayı yok sayabilirsin; şifren değişmez.

                ---
                Your NinetyDuel password reset code is %s (valid for 15 minutes).
                If you did not ask for it, you can ignore this e-mail.
                """.formatted(user.getUsername(), code, code));
        if (sent) {
            log.info("Password reset e-mail sent to {} (user {})", mask(user.getEmail()), user.getId());
        } else if (logCodes) {
            log.info("[dev] Password reset code for {}: {}", user.getEmail(), code);
        }
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void resetPassword(String email, String code, String newPassword) {
        User user = findUser(email).orElseThrow(PasswordResetService::invalid);
        Instant now = Instant.now(clock);
        PasswordResetCode current = codeRepository.findFirstByUserOrderByCreatedAtDesc(user)
                .filter(c -> c.getUsedAt() == null && c.getExpiresAt().isAfter(now) && c.getAttempts() < MAX_ATTEMPTS)
                .orElseThrow(PasswordResetService::invalid);

        if (!passwordEncoder.matches(code, current.getCodeHash())) {
            current.setAttempts(current.getAttempts() + 1); // kept: noRollbackFor
            codeRepository.save(current);
            throw invalid();
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        // sign out every existing session; a token's iat has whole seconds, so the cut-off does too
        user.setTokensValidAfter(now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
        userRepository.save(user);
        current.setUsedAt(now); // managed entity: the bulk update below does not refresh it
        codeRepository.save(current);
        codeRepository.invalidateAll(user, now);
        log.info("Password reset for user {}", user.getId());
    }

    /** E-mails are stored as typed at sign-up, so the lookup ignores case. */
    private Optional<User> findUser(String email) {
        return userRepository.findFirstByEmailIgnoreCase(email.trim()).filter(u -> u.getDeletedAt() == null);
    }

    /** ninetyduel@gmail.com -> ni***@gmail.com (logs must not hold full addresses). */
    static String mask(String email) {
        String e = email == null ? "" : email.trim();
        int at = e.indexOf('@');
        if (at <= 0) return "***";
        return e.substring(0, Math.min(2, at)) + "***" + e.substring(at);
    }

    private static ApiException invalid() {
        return new ApiException("Kod hatalı ya da süresi dolmuş", HttpStatus.BAD_REQUEST, INVALID_CODE);
    }
}
