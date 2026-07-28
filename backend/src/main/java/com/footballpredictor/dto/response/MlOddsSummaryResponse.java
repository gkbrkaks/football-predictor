package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MlOddsSummaryResponse {
    private OddsOptionResponse home;
    private OddsOptionResponse draw;
    private OddsOptionResponse away;
    private int marketCount;
}
