package com.footballpredictor.security;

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
    void h2ConsoleClosedOutsideDev() throws Exception {
        mockMvc.perform(get("/h2-console/")).andExpect(status().isForbidden());
    }
}
