package com.footballpredictor.config;

import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Ensures each scheduled job runs on only one instance at a time when the API is scaled out.
 * The {@code shedlock} table is created by Flyway (V17); the statement below also covers
 * profiles that run without Flyway (dev/test on H2).
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
@Slf4j
public class SchedulerLockConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        try {
            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS shedlock (
                        name VARCHAR(64) NOT NULL PRIMARY KEY,
                        lock_until TIMESTAMP NOT NULL,
                        locked_at TIMESTAMP NOT NULL,
                        locked_by VARCHAR(255) NOT NULL)
                    """);
        } catch (Exception e) {
            log.warn("Could not ensure shedlock table: {}", e.getMessage());
        }
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(jdbc)
                .usingDbTime()
                .build());
    }
}
