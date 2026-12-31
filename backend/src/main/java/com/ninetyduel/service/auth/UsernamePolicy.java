package com.ninetyduel.service.auth;

import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.UserRepository;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Rules for usernames chosen after Google sign-in or changed in settings, and suggestions from a name. */
@Component
@RequiredArgsConstructor
public class UsernamePolicy {

    /** 3-20 letters (any alphabet), digits, dot or underscore. */
    private static final Pattern VALID = Pattern.compile("^[\\p{L}\\p{N}._]{3,20}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;

    public static boolean isValid(String username) {
        return username != null && VALID.matcher(username).matches();
    }

    public String requireValidAndFree(String raw) {
        String username = raw == null ? "" : raw.trim();
        if (!isValid(username)) {
            throw new ApiException("Kullanıcı adı 3-20 karakter olmalı; harf, rakam, nokta ve alt çizgi kullanabilirsin.",
                    HttpStatus.BAD_REQUEST);
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ApiException("Username already in use", HttpStatus.CONFLICT);
        }
        return username;
    }

    public boolean isFree(String username) {
        return isValid(username) && !userRepository.existsByUsernameIgnoreCase(username.trim());
    }

    /** "Gökberk Aksakallı" -> gokberk, or gokberk_27 when taken. Falls back to the e-mail's local part. */
    public String suggest(String name, String email) {
        String base = slug(firstWord(name));
        if (base.length() < 3) base = slug(name);
        if (base.length() < 3 && email != null) base = slug(email.substring(0, Math.max(0, email.indexOf('@'))));
        if (base.length() < 3) base = "oyuncu";
        if (base.length() > 15) base = base.substring(0, 15);
        if (isFree(base)) return base;
        for (int i = 0; i < 20; i++) {
            String candidate = base + "_" + (10 + RANDOM.nextInt(i < 10 ? 90 : 9990));
            if (isFree(candidate)) return candidate;
        }
        return base + "_" + System.currentTimeMillis() % 100000;
    }

    private static String firstWord(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    static String slug(String text) {
        if (text == null) return "";
        String lower = text.toLowerCase(Locale.ROOT).replace("ı", "i").replace("ß", "ss");
        String plain = Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return plain.replaceAll("[^a-z0-9._]", "");
    }
}
