package com.ninetyduel.controller;

import com.ninetyduel.dto.response.DemoStatusResponse;
import com.ninetyduel.service.DemoRoundService;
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
