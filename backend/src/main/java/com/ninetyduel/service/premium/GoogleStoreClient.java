package com.ninetyduel.service.premium;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/**
 * Google Play Developer API (purchases.subscriptionsv2) with a service account.
 * https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2
 */
@Component
@Slf4j
public class GoogleStoreClient {

    static final String SCOPE = "https://www.googleapis.com/auth/androidpublisher";
    static final String BASE_URL = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/";

    private final PremiumProperties.Google config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private GoogleCredentials credentials;

    @Autowired
    public GoogleStoreClient(PremiumProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, RestClient.builder());
    }

    GoogleStoreClient(PremiumProperties properties, ObjectMapper objectMapper, RestClient.Builder builder) {
        this.config = properties.getGoogle();
        this.objectMapper = objectMapper;
        this.restClient = builder.baseUrl(BASE_URL).build();
        if (isConfigured()) {
            try (InputStream json = serviceAccount()) {
                credentials = GoogleCredentials.fromStream(json).createScoped(List.of(SCOPE));
                log.info("Google Play verification ready (package={})", config.getPackageName());
            } catch (Exception e) {
                log.error("Google Play verification could not be initialised: {}", e.getMessage());
            }
        } else {
            log.warn("Google Play verification not configured (premium.google.*)");
        }
    }

    public boolean isConfigured() {
        return !config.getPackageName().isBlank()
                && (!config.getServiceAccountJson().isBlank() || !config.getServiceAccountPath().isBlank());
    }

    public boolean isReady() {
        return credentials != null;
    }

    public StoreSubscriptionState fetch(String purchaseToken) {
        ensureReady();
        try {
            String body = restClient.get()
                    .uri(config.getPackageName() + "/purchases/subscriptionsv2/tokens/" + encode(purchaseToken))
                    .header("Authorization", "Bearer " + accessToken())
                    .retrieve()
                    .body(String.class);
            return toState(purchaseToken, objectMapper.readTree(body));
        } catch (RestClientResponseException e) {
            boolean notFound = e.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(404))
                    || e.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(410));
            throw new StoreVerificationException("Google Play: " + e.getStatusCode() + googleReason(e), notFound, e);
        } catch (IOException e) {
            throw new StoreVerificationException("Google Play'e ulaşılamadı", false, e);
        }
    }

    /** Google's own explanation (e.g. missing permission, API disabled), for the server log. */
    private String googleReason(RestClientResponseException e) {
        try {
            String message = objectMapper.readTree(e.getResponseBodyAsString()).path("error").path("message").asText("");
            if (message.isBlank()) return "";
            return " - " + (message.length() > 300 ? message.substring(0, 300) + "…" : message);
        } catch (Exception ignored) {
            return "";
        }
    }

    /** Must be called within 3 days of purchase, otherwise Google refunds and cancels it. */
    public void acknowledge(String productId, String purchaseToken) {
        ensureReady();
        try {
            restClient.post()
                    .uri(config.getPackageName() + "/purchases/subscriptions/" + encode(productId)
                            + "/tokens/" + encode(purchaseToken) + ":acknowledge")
                    .header("Authorization", "Bearer " + accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{}")
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException | IOException e) {
            // not fatal: the next verification / reconciliation retries
            log.warn("Google Play acknowledge failed for {}: {}", productId, e.getMessage());
        }
    }

    static StoreSubscriptionState toState(String purchaseToken, JsonNode json) {
        JsonNode item = json.path("lineItems").path(0);
        String state = json.path("subscriptionState").asText("");
        SubscriptionStatus status = switch (state) {
            // CANCELED = auto-renew turned off, still entitled until expiryTime
            case "SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_CANCELED" -> SubscriptionStatus.ACTIVE;
            case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD" -> SubscriptionStatus.GRACE_PERIOD;
            case "SUBSCRIPTION_STATE_ON_HOLD" -> SubscriptionStatus.BILLING_RETRY;
            case "SUBSCRIPTION_STATE_PAUSED" -> SubscriptionStatus.PAUSED;
            case "SUBSCRIPTION_STATE_PENDING" -> SubscriptionStatus.PENDING;
            default -> SubscriptionStatus.EXPIRED;
        };
        return StoreSubscriptionState.builder()
                .platform(StorePlatform.GOOGLE)
                .storeId(purchaseToken)
                .productId(item.path("productId").asText(null))
                .status(status)
                .autoRenew(item.path("autoRenewingPlan").path("autoRenewEnabled").asBoolean(false))
                .startedAt(parse(json.path("startTime").asText(null)))
                .expiresAt(parse(item.path("expiryTime").asText(null)))
                .environment(json.has("testPurchase") ? "SANDBOX" : "PRODUCTION")
                .accountToken(json.path("externalAccountIdentifiers").path("obfuscatedExternalAccountId").asText(null))
                .replacesStoreId(json.path("linkedPurchaseToken").asText(null))
                .needsAcknowledge("ACKNOWLEDGEMENT_STATE_PENDING".equals(json.path("acknowledgementState").asText()))
                .inTrial(isFreeTrial(item))
                .build();
    }

    /** lineItems[].offerPhase.freeTrial (newer API); falls back to a "trial" offer id / tag. */
    static boolean isFreeTrial(JsonNode item) {
        if (item.path("offerPhase").has("freeTrial")) {
            return true;
        }
        JsonNode offer = item.path("offerDetails");
        if (offer.path("offerId").asText("").toLowerCase().contains("trial")) {
            return true;
        }
        for (JsonNode tag : offer.path("offerTags")) {
            if (tag.asText("").toLowerCase().contains("trial")) {
                return true;
            }
        }
        return false;
    }

    private static Instant parse(String value) {
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }

    private String accessToken() throws IOException {
        credentials.refreshIfExpired();
        return credentials.getAccessToken().getTokenValue();
    }

    private InputStream serviceAccount() throws IOException {
        return !config.getServiceAccountJson().isBlank()
                ? new ByteArrayInputStream(config.getServiceAccountJson().getBytes(StandardCharsets.UTF_8))
                : Files.newInputStream(Path.of(config.getServiceAccountPath()));
    }

    private void ensureReady() {
        if (!isReady()) {
            throw new StoreVerificationException("Google Play doğrulaması yapılandırılmamış", false, null);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
