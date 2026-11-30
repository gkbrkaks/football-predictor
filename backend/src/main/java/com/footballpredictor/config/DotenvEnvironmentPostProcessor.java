package com.footballpredictor.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Loads backend/.env or ./.env into Spring environment (ODDS_API_KEY, JWT_SECRET, etc.).
 */
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path envFile = Stream.of(
                Path.of(".env"),
                Path.of("backend/.env"),
                Path.of(System.getProperty("user.dir"), ".env"),
                Path.of(System.getProperty("user.dir"), "backend/.env")
        ).filter(Files::isRegularFile).findFirst().orElse(null);

        if (envFile == null) {
            return;
        }

        Map<String, Object> props = new HashMap<>();
        try {
            List<String> lines = Files.readAllLines(envFile);
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eq).trim();
                String value = trimmed.substring(eq + 1).trim();
                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                props.put(key, value);
                if ("FOOTBALL_DATA_TOKEN".equals(key)) {
                    props.put("football.data.football-data.token", value);
                }
                if ("ODDS_API_KEY".equals(key)) {
                    props.put("football.data.odds-api.api-key", value);
                }
            }
            // shown in the startup log line, so it is obvious which .env file was used
            props.put("app.dotenv.path", envFile.toAbsolutePath().normalize().toString());
            if (!props.isEmpty()) {
                environment.getPropertySources().addFirst(new MapPropertySource("dotenv", props));
            }
        } catch (IOException ignored) {
            // .env is optional
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
