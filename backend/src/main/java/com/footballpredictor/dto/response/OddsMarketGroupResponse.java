package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class OddsMarketGroupResponse {
    private String marketName;
    private List<OddsOptionResponse> options;
}
