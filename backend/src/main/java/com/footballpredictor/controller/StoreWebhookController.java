package com.footballpredictor.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.service.premium.PremiumProperties;
import com.footballpredictor.service.premium.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Server-to-server notifications from the stores. Public endpoints: Apple payloads are verified
 * with Apple's certificate chain, Google pushes must carry the shared ?token=. Either way the
 * notification only triggers a re-read of the subscription from the store API.
 */
@RestController
@RequestMapping("/api/store")
@RequiredArgsConstructor
public class StoreWebhookController {

    private final PremiumService premiumService;
    private final PremiumProperties properties;

    public record AppleNotificationBody(String signedPayload) {}

    /** App Store Connect → App Information → App Store Server Notifications (Version 2). */
    @PostMapping("/apple/notifications")
    public ResponseEntity<Void> apple(@RequestBody AppleNotificationBody body) {
        if (body == null || body.signedPayload() == null || body.signedPayload().isBlank()) {
            throw new ApiException("signedPayload gerekli", HttpStatus.BAD_REQUEST);
        }
        premiumService.handleAppleNotification(body.signedPayload());
        return ResponseEntity.ok().build();
    }

    /** Google Cloud Pub/Sub push subscription for Play real-time developer notifications. */
    @PostMapping("/google/notifications")
    public ResponseEntity<Void> google(@RequestParam(value = "token", required = false) String token,
                                       @RequestBody JsonNode body) {
        String expected = properties.getGoogle().getRtdnToken();
        if (expected == null || expected.isBlank() || token == null
                || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException("Yetkisiz", HttpStatus.FORBIDDEN);
        }
        premiumService.handleGoogleNotification(body);
        return ResponseEntity.ok().build();
    }
}
