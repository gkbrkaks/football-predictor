package com.footballpredictor.config;

import com.footballpredictor.service.DemoRoundService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "football.demo-cycle.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DemoRoundInitializer implements ApplicationRunner {

    private final DemoRoundService demoRoundService;

    @Override
    public void run(ApplicationArguments args) {
        demoRoundService.recoverOverdueTransitions();
    }
}
