package com.footballpredictor.dto.response;

import com.footballpredictor.enums.DemoPhase;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class DemoStatusResponse {
    private boolean enabled;
    private DemoPhase phase;
    private Instant transitionAt;
    private long secondsRemaining;
    private String message;
}
