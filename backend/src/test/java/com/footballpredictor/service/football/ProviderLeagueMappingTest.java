package com.footballpredictor.service.football;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderLeagueMappingTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void oddsApiLeagueObjectIsSplitIntoCountryAndName() throws Exception {
        ExternalMatchDto.ExternalMatchDtoBuilder b = ExternalMatchDto.builder();
        OddsApiProvider.applyLeague(mapper.readTree(
                "{\"name\":\"Turkey - Super Lig\",\"slug\":\"turkey-super-lig\"}"), b);
        ExternalMatchDto dto = b.build();
        assertThat(dto.getCompetitionExternalId()).isEqualTo("turkey-super-lig");
        assertThat(dto.getCompetitionName()).isEqualTo("Super Lig");
        assertThat(dto.getCompetitionCountry()).isEqualTo("Turkey");
    }

    @Test
    void oddsApiLeagueAsPlainStringAndMissing() throws Exception {
        ExternalMatchDto.ExternalMatchDtoBuilder b = ExternalMatchDto.builder();
        OddsApiProvider.applyLeague(mapper.readTree("\"UEFA Champions League\""), b);
        assertThat(b.build().getCompetitionName()).isEqualTo("UEFA Champions League");
        assertThat(b.build().getCompetitionExternalId()).isEqualTo("UEFA Champions League");

        ExternalMatchDto.ExternalMatchDtoBuilder empty = ExternalMatchDto.builder();
        OddsApiProvider.applyLeague(null, empty);
        assertThat(empty.build().getCompetitionName()).isNull();
    }

    @Test
    void oddsApiEventDeserializesLeague() throws Exception {
        var event = mapper.readValue("""
                {"id": 1, "home": "A", "away": "B", "date": "2026-11-29T17:00:00Z", "status": "pending",
                 "league": {"name": "England - Premier League", "slug": "england-premier-league"}}
                """, com.footballpredictor.service.football.oddsapi.OddsEvent.class);
        assertThat(event.getLeague().path("slug").asText()).isEqualTo("england-premier-league");
    }
}
