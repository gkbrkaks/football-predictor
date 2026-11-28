package com.footballpredictor;

import com.footballpredictor.service.football.FootballDataProvider;
import com.footballpredictor.service.odds.OddsProvider;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** The application must start with every supported provider (no API keys configured). */
class ProviderContextTest {

    @Nested
    @SpringBootTest(properties = {"football.data.provider=api-football", "football.sync.enabled=false"})
    @ActiveProfiles("test")
    class ApiFootball {
        @Autowired ApplicationContext ctx;

        @Test
        void starts() {
            assertThat(ctx.getBean(FootballDataProvider.class).getClass().getSimpleName()).isEqualTo("ApiFootballProvider");
            assertThat(ctx.getBean(OddsProvider.class).getClass().getSimpleName()).isEqualTo("ApiFootballOddsProvider");
        }
    }

    @Nested
    @SpringBootTest(properties = {"football.data.provider=odds-api", "football.sync.enabled=false"})
    @ActiveProfiles("test")
    class OddsApi {
        @Autowired ApplicationContext ctx;

        @Test
        void starts() {
            assertThat(ctx.getBean(OddsProvider.class).getClass().getSimpleName()).isEqualTo("OddsApiOddsProvider");
        }
    }

    @Nested
    @SpringBootTest(properties = {"football.data.provider=mock", "football.sync.enabled=false"})
    @ActiveProfiles("test")
    class Mock {
        @Autowired ApplicationContext ctx;

        @Test
        void startsWithoutOddsProvider() {
            assertThat(ctx.getBeanNamesForType(OddsProvider.class)).isEmpty();
        }
    }
}
