package com.footballpredictor.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/** A single line at startup telling which build, profile, port, database and .env file are in use. */
@Component
@Slf4j
public class StartupInfoLogger {

    private final Environment env;
    private final ObjectProvider<BuildProperties> build;

    public StartupInfoLogger(Environment env, ObjectProvider<BuildProperties> build) {
        this.env = env;
        this.build = build;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logStartup() {
        BuildProperties b = build.getIfAvailable();
        String profiles = env.getActiveProfiles().length == 0 ? "default" : String.join(",", Arrays.asList(env.getActiveProfiles()));
        String db = env.getProperty("spring.datasource.url", "?").replaceAll("//[^@/]*@", "//");
        log.info("=== API ready | build {} | profiles {} | port {} | db {} | .env {} | working dir {}",
                b != null ? b.getTime() : "IDE (no build-info)",
                profiles,
                env.getProperty("local.server.port", env.getProperty("server.port", "8080")),
                db,
                env.getProperty("app.dotenv.path", "NOT FOUND"),
                System.getProperty("user.dir"));
    }
}
