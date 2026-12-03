package com.ninetyduel.service.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FcmClientTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://fcm.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final FcmClient client = new FcmClient(new ObjectMapper(), builder,
            GoogleCredentials.create(new AccessToken("access-123", new Date(System.currentTimeMillis() + 3_600_000))),
            "demo-project");

    @Test
    void sendsAnHttpV1MessageWithNotificationDataAndBadge() {
        server.expect(requestTo("https://fcm.test/v1/projects/demo-project/messages:send"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer access-123"))
                .andExpect(jsonPath("$.message.token").value("tok-1"))
                .andExpect(jsonPath("$.message.notification.title").value("Kupon kazandı!"))
                .andExpect(jsonPath("$.message.data.couponId").value("42"))
                .andExpect(jsonPath("$.message.apns.payload.aps.badge").value(3))
                .andRespond(withSuccess("{\"name\":\"projects/demo-project/messages/1\"}", MediaType.APPLICATION_JSON));

        assertThat(client.send("tok-1", "Kupon kazandı!", "+300 puan", Map.of("couponId", "42"), 3))
                .isEqualTo(FcmClient.Result.SENT);
        server.verify();
    }

    @Test
    void badgeOnlyMessageHasNoNotification() {
        server.expect(requestTo("https://fcm.test/v1/projects/demo-project/messages:send"))
                .andExpect(jsonPath("$.message.token").value("tok-2"))
                .andExpect(jsonPath("$.message.notification").doesNotExist())
                .andExpect(jsonPath("$.message.apns.payload.aps.badge").value(0))
                .andExpect(jsonPath("$.message.apns.payload.aps.sound").doesNotExist())
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThat(client.sendBadge("tok-2", 0)).isEqualTo(FcmClient.Result.SENT);
        server.verify();
    }

    @Test
    void unregisteredTokensAreReported() {
        server.expect(requestTo("https://fcm.test/v1/projects/demo-project/messages:send"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"status\":\"NOT_FOUND\",\"details\":[{\"errorCode\":\"UNREGISTERED\"}]}}"));
        assertThat(client.send("old", "t", "b", Map.of(), 0)).isEqualTo(FcmClient.Result.UNREGISTERED);
    }

    @Test
    void serverErrorsAreFailuresNotUnregistered() {
        server.expect(requestTo("https://fcm.test/v1/projects/demo-project/messages:send"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(client.send("tok", "t", "b", Map.of(), 0)).isEqualTo(FcmClient.Result.FAILED);
    }

    @Test
    void disabledWithoutCredentials() {
        FcmClient off = new FcmClient(new ObjectMapper(), RestClient.builder(), null, null);
        assertThat(off.isEnabled()).isFalse();
        assertThat(off.send("tok", "t", "b", Map.of(), 0)).isEqualTo(FcmClient.Result.FAILED);
    }
}
