package com.ninetyduel.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Plain-text e-mails through any SMTP provider (spring.mail.*). Disabled when no SMTP host is set. */
@Service
@Slf4j
public class MailService {

    private final ObjectProvider<JavaMailSender> sender;
    private final String host;
    private final String from;

    private final int port;
    private final String username;
    private final boolean hasPassword;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${spring.mail.host:}") String host,
                       @Value("${spring.mail.port:587}") int port,
                       @Value("${spring.mail.username:}") String username,
                       @Value("${spring.mail.password:}") String password,
                       @Value("${app.mail.from:no-reply@example.com}") String from) {
        this.sender = sender;
        this.host = host;
        this.port = port;
        this.username = username;
        this.hasPassword = password != null && !password.isBlank();
        this.from = from;
    }

    /** One line at startup so a missing / misnamed .env entry is visible right away (never logs the password). */
    @jakarta.annotation.PostConstruct
    void logConfiguration() {
        if (!isEnabled()) {
            log.warn("E-mail disabled: SMTP_HOST is empty (is backend/.env loaded from the working directory?)");
            return;
        }
        log.info("E-mail via {}:{} as '{}' (password {}), from '{}'",
                host, port, username, hasPassword ? "set" : "MISSING", from);
        if (username == null || username.isBlank() || !hasPassword) {
            log.warn("SMTP_USERNAME (or SMTP_USER) / SMTP_PASSWORD is empty: the SMTP server will most likely reject e-mails");
        }
    }

    public boolean isEnabled() {
        return host != null && !host.isBlank() && sender.getIfAvailable() != null;
    }

    /** @return true when the mail was handed to the SMTP server */
    public boolean send(String to, String subject, String text) {
        return send(to, subject, text, null);
    }

    /** @param replyTo where a reply goes (null = the sender) */
    public boolean send(String to, String subject, String text, String replyTo) {
        JavaMailSender mail = sender.getIfAvailable();
        if (!isEnabled()) {
            log.warn("E-mail is not configured (SMTP_HOST empty): nothing was sent");
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            if (replyTo != null && !replyTo.isBlank()) {
                message.setReplyTo(replyTo);
            }
            message.setSubject(subject);
            message.setText(text);
            mail.send(message);
            log.info("E-mail handed to {} for delivery", host);
            return true;
        } catch (MailException e) {
            log.error("Sending e-mail via {} failed: {}", host, e.getMessage(), e);
            return false;
        }
    }
}
