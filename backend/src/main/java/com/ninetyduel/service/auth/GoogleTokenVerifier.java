package com.ninetyduel.service.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.ninetyduel.exception.ApiException;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Checks a Google ID token from "Google ile devam et" with Google's tokeninfo endpoint, which validates the
 * signature and expiry. We then require one of our OAuth client IDs as audience and a verified e-mail.
 */
@Slf4j
@Component
public class GoogleTokenVerifier {

    private static final String TOKENINFO = "https://oauth2.googleapis.com/tokeninfo?id_token={token}";
    private static final List<String> ISSUERS = List.of("accounts.google.com", "https://accounts.google.com");

    private final List<String> clientIds;
    private final RestClient http = RestClient.create();

    public GoogleTokenVerifier(@Value("${app.google-sign-in.client-ids:}") String clientIds) {
        this.clientIds = Arrays.stream(clientIds.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public boolean enabled() {
        return !clientIds.isEmpty();
    }

    public GoogleIdentity verify(String idToken) {
        if (!enabled()) {
            throw new ApiException("Google ile giriş şu an kullanılamıyor.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (idToken == null || idToken.isBlank() || idToken.length() > 4096) {
            throw invalid();
        }
        JsonNode info;
        try {
            info = http.get().uri(TOKENINFO, idToken).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            throw invalid();
        } catch (RuntimeException ex) {
            log.warn("Google tokeninfo request failed: {}", ex.getMessage());
            throw new ApiException("Google ile giriş şu an kullanılamıyor.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (info == null || !clientIds.contains(info.path("aud").asText())
                || !ISSUERS.contains(info.path("iss").asText())
                || info.path("sub").asText().isBlank()) {
            throw invalid();
        }
        String email = info.path("email").asText("").trim().toLowerCase(java.util.Locale.ROOT);
        if (email.isEmpty() || !"true".equals(info.path("email_verified").asText())) {
            throw new ApiException("Google hesabının e-posta adresi doğrulanmamış.", HttpStatus.UNAUTHORIZED);
        }
        String name = info.path("name").asText(info.path("given_name").asText(""));
        return new GoogleIdentity(info.path("sub").asText(), email, name);
    }

    private static ApiException invalid() {
        return new ApiException("Google hesabı doğrulanamadı. Tekrar dene.", HttpStatus.UNAUTHORIZED);
    }

    public record GoogleIdentity(String sub, String email, String name) {}
}
