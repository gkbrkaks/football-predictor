package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class BatchSubmitResponse {
    private int submittedCount;
    private List<PredictionResponse> predictions;
}
