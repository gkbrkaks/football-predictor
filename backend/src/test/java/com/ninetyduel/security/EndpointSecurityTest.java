package com.ninetyduel.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndpointSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registrationRequiresAgeConfirmationAndStartsWithoutDisclaimer() throws Exception {
        String base = "{\"username\":\"agecheck\",\"email\":\"agecheck@test.dev\",\"password\":\"secret123\"";
        mockMvc.perform(post("/api/auth/register").with(r -> { r.setRemoteAddr("10.7.7.7"); return r; })
                        .contentType("application/json").content(base + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register").with(r -> { r.setRemoteAddr("10.7.7.8"); return r; })
                        .contentType("application/json").content(base + ",\"ageConfirmed\":true}"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.user.disclaimerAccepted").value(false));
    }

    @Test
    void webAppOriginPassesCorsPreflightOthersDoNot() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/auth/login")
                        .header("Origin", "https://ninetyduel.com")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Access-Control-Allow-Origin", "https://ninetyduel.com"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/auth/login")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
        // a real request from the web app carries the header too
        mockMvc.perform(get("/api/leaderboard").header("Origin", "https://www.ninetyduel.com"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Access-Control-Allow-Origin", "https://www.ninetyduel.com"));
    }

    @Test
    void publicLeaderboardStaysOpenWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/leaderboard")).andExpect(status().isOk());
    }

    @Test
    void malformedBodyIsA400NotAMasked403() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(r -> { r.setRemoteAddr("10.6.6.6"); return r; })
                        .contentType("application/json").content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void internalEndpointsRequireKey() throws Exception {
        mockMvc.perform(post("/api/internal/results/sync")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/internal/results/sync").header(InternalApiKeyFilter.HEADER, "wrong"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/internal/results/sync").header(InternalApiKeyFilter.HEADER, "test-internal-key"))
                .andExpect(status().isOk());
    }

    @Test
    void demoResetRequiresKeyButStatusIsPublic() throws Exception {
        mockMvc.perform(get("/api/demo/status")).andExpect(status().isOk());
        mockMvc.perform(post("/api/demo/reset")).andExpect(status().isForbidden());
    }

    @Test
    void healthIsPublicMetricsNeedKey() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.components").doesNotExist());
        mockMvc.perform(get("/actuator/health").header(InternalApiKeyFilter.HEADER, "test-internal-key"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.components.footballData.details.provider").value("mock"));
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/metrics").header(InternalApiKeyFilter.HEADER, "test-internal-key"))
                .andExpect(status().isOk());
    }

    @Test
    void loginIsRateLimitedPerClient() throws Exception {
        String body = "{\"email\":\"nobody@test.dev\",\"password\":\"wrong-password\"}";
        int limited = 0;
        for (int i = 0; i < 12; i++) {
            int code = mockMvc.perform(post("/api/auth/login")
                            .with(r -> { r.setRemoteAddr("10.9.9.9"); return r; })
                            .contentType("application/json").content(body))
                    .andReturn().getResponse().getStatus();
            if (code == 429) {
                limited++;
            }
        }
        org.assertj.core.api.Assertions.assertThat(limited).isEqualTo(2);
    }

    @Test
    void storeWebhooksArePublicButGoogleNeedsToken() throws Exception {
        // Apple: reachable without login, invalid payload is rejected by verification (not configured here)
        mockMvc.perform(post("/api/store/apple/notifications").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        // Google: shared token required
        mockMvc.perform(post("/api/store/google/notifications").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        // premium endpoints need a user
        mockMvc.perform(get("/api/premium/status")).andExpect(status().isForbidden());
    }

    @Test
    void h2ConsoleClosedOutsideDev() throws Exception {
        mockMvc.perform(get("/h2-console/")).andExpect(status().isForbidden());
    }
}
