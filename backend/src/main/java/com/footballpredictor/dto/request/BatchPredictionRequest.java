package com.footballpredictor.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class BatchPredictionRequest {
    @NotEmpty
    @Valid
    private List<PredictionRequest> predictions;
}
