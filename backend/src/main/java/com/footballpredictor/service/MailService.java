package com.footballpredictor.service;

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

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${spring.mail.host:}") String host,
                       @Value("${app.mail.from:no-reply@example.com}") String from) {
        this.sender = sender;
        this.host = host;
        this.from = from;
    }

    public boolean isEnabled() {
        return host != null && !host.isBlank() && sender.getIfAvailable() != null;
    }

    /** @return true when the mail was handed to the SMTP server */
    public boolean send(String to, String subject, String text) {
        JavaMailSender mail = sender.getIfAvailable();
        if (!isEnabled()) {
            log.warn("E-mail is not configured (SMTP_HOST); '{}' was not sent", subject);
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mail.send(message);
            return true;
        } catch (MailException e) {
            log.error("Sending '{}' failed: {}", subject, e.getMessage());
            return false;
        }
    }
}
