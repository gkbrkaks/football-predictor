package com.footballpredictor.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MlOddsSummaryResponse {
    private OddsOptionResponse home;
    private OddsOptionResponse draw;
    private OddsOptionResponse away;
    private int marketCount;
}
