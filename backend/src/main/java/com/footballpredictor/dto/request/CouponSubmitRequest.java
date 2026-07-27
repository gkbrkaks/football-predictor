package com.footballpredictor.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class CouponSubmitRequest {
    @NotNull
    @Min(100)
    private Integer stakeAmount;

    @NotEmpty
    @Valid
    private List<CouponSelectionRequest> selections;
}
