package com.footballpredictor.controller;

import com.footballpredictor.dto.response.DemoStatusResponse;
import com.footballpredictor.service.DemoRoundService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/demo")
@RequiredArgsConstructor
public class DemoController {

    private final DemoRoundService demoRoundService;

    @GetMapping("/status")
    public DemoStatusResponse status() {
        return demoRoundService.getStatus();
    }

    @PostMapping("/reset")
    public Map<String, String> forceReset() {
        demoRoundService.forceResetToBetting();
        return Map.of("message", demoRoundService.getStatus().getMessage());
    }
}
