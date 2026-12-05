package com.ninetyduel.service.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Firebase Cloud Messaging HTTP v1 (https://firebase.google.com/docs/cloud-messaging/send-message)
 * with a service account; no Firebase Admin SDK needed.
 */
@Component
@Slf4j
public class FcmClient {

    public enum Result { SENT, UNREGISTERED, FAILED }

    private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String projectId;
    private final GoogleCredentials credentials;

    @Autowired
    public FcmClient(ObjectMapper objectMapper,
                     @Value("${push.firebase.service-account-path:}") String serviceAccountPath,
                     @Value("${push.firebase.project-id:}") String projectId,
                     @Value("${push.firebase.base-url:https://fcm.googleapis.com}") String baseUrl) {
        this(objectMapper, RestClient.builder().baseUrl(baseUrl), loadCredentials(serviceAccountPath),
                resolveProjectId(objectMapper, serviceAccountPath, projectId));
    }

    FcmClient(ObjectMapper objectMapper, RestClient.Builder builder, GoogleCredentials credentials, String projectId) {
        this.objectMapper = objectMapper;
        this.restClient = builder.build();
        this.credentials = credentials;
        this.projectId = projectId;
        if (isEnabled()) {
            log.info("Push notifications via FCM, project {}", projectId);
        } else {
            log.warn("Push notifications disabled: FIREBASE_SERVICE_ACCOUNT_PATH not set");
        }
    }

    public boolean isEnabled() {
        return credentials != null && projectId != null && !projectId.isBlank();
    }

    /**
     * iOS only: sets the app-icon badge without showing anything. Priority 10: with 5 APNs may hold
     * the push back for a long time (power saving), leaving a badge for notifications already read.
     */
    public Result sendBadge(String token, long badge) {
        if (!isEnabled()) {
            return Result.FAILED;
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", token);
        message.put("apns", Map.of(
                "headers", Map.of("apns-priority", "10", "apns-push-type", "alert"),
                "payload", Map.of("aps", Map.of("badge", badge))));
        return post(message);
    }

    /** @param data string values only (FCM requirement) */
    public Result send(String token, String title, String body, Map<String, String> data, long badge) {
        if (!isEnabled()) {
            return Result.FAILED;
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", token);
        message.put("notification", Map.of("title", title, "body", body == null ? "" : body));
        message.put("data", data);
        message.put("android", Map.of("priority", "HIGH", "notification", Map.of("sound", "default")));
        message.put("apns", Map.of(
                "headers", Map.of("apns-priority", "10"),
                "payload", Map.of("aps", Map.of("sound", "default", "badge", badge))));
        return post(message);
    }

    private Result post(Map<String, Object> message) {
        try {
            restClient.post()
                    .uri("/v1/projects/{project}/messages:send", projectId)
                    .header("Authorization", "Bearer " + accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("message", message))
                    .retrieve()
                    .toBodilessEntity();
            return Result.SENT;
        } catch (RestClientResponseException e) {
            String response = e.getResponseBodyAsString();
            // app uninstalled / token rotated: the token will never work again
            if (e.getStatusCode().value() == 404 || response.contains("UNREGISTERED")
                    || (e.getStatusCode().value() == 400 && response.contains("registration token"))) {
                return Result.UNREGISTERED;
            }
            log.warn("FCM send failed ({}): {}", e.getStatusCode().value(), response);
            return Result.FAILED;
        } catch (Exception e) {
            log.warn("FCM send failed: {}", e.getMessage());
            return Result.FAILED;
        }
    }

    private String accessToken() throws java.io.IOException {
        credentials.refreshIfExpired();
        return credentials.getAccessToken().getTokenValue();
    }

    private static GoogleCredentials loadCredentials(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        try (InputStream in = new FileInputStream(path)) {
            return GoogleCredentials.fromStream(in).createScoped(List.of(SCOPE));
        } catch (Exception e) {
            log.error("Cannot read Firebase service account {}: {}", path, e.getMessage());
            return null;
        }
    }

    /** FIREBASE_PROJECT_ID, or "project_id" from the service account file. */
    private static String resolveProjectId(ObjectMapper mapper, String path, String configured) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        if (path == null || path.isBlank()) {
            return null;
        }
        try (InputStream in = new FileInputStream(path)) {
            return mapper.readTree(in).path("project_id").asText(null);
        } catch (Exception e) {
            return null;
        }
    }
}
